package org.sopt.controller.diary.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.sopt.aws.s3.dto.Purpose;
import org.sopt.aws.s3.service.S3Service;
import org.sopt.controller.diary.dto.CreateDiaryReq;
import org.sopt.controller.diary.dto.DiaryRes;
import org.sopt.controller.diary.exception.DiaryApiErrorCode;
import org.sopt.controller.diary.exception.DiaryFeedbackFailedException;
import org.sopt.controller.diary.exception.DiaryImagePurposeMismatchException;
import org.sopt.controller.diary.exception.DiaryRecoveryRequiredException;
import org.sopt.controller.diaryfeedback.service.DiaryFeedbackService;
import org.sopt.controller.recommend.service.RecommendService;
import org.sopt.diary.domain.Diary;
import org.sopt.diary.facade.DiaryFacade;
import org.sopt.diaryfeedback.diff.dto.DiaryDetailsRes;
import org.sopt.diaryfeedback.diff.prompt.DiaryFeedbackPrompt;
import org.sopt.diaryfeedback.diff.service.DiaryDiffService;
import org.sopt.diaryfeedback.domain.DiaryFeedback;
import org.sopt.feedalarm.facade.FeedAlarmFacade;
import org.sopt.likeddiary.facade.LikedDiaryFacade;
import org.sopt.openai.OpenAIService;
import org.sopt.openai.dto.res.GptFeedbackResponse;
import org.sopt.openai.exception.GptResponseParsingException;
import org.sopt.openai.exception.GptServerInvalidResponseException;
import org.sopt.openai.exception.OpenAIErrorCode;
import org.sopt.recommend.domain.Recommend;
import org.sopt.recoveryticket.domain.RecoveryTicket;
import org.sopt.recoveryticket.facade.RecoveryTicketFacade;
import org.sopt.user.domain.User;
import org.sopt.user.facade.UserFacade;
import org.sopt.usercalendar.domain.WriteStatus;
import org.sopt.usercalendar.facade.UserCalendarFacade;
import org.sopt.userprofile.facade.UserProfileFacade;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
@Slf4j
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class DiaryService {

    private static final int MAX_FEEDBACK_SENTENCE_LENGTH = 500;

    private final UserFacade userFacade;
    private final DiaryFacade diaryFacade;
    private final LikedDiaryFacade likedDiaryFacade;
    private final OpenAIService openAiService;
    private final DiaryFeedbackService diaryFeedbackService;
    private final RecommendService recommendService;
    private final DiaryDiffService diaryDiffService;
    private final RecoveryTicketFacade recoveryTicketFacade;
    private final UserProfileFacade userProfileFacade;
    private final UserCalendarFacade userCalendarFacade;
    private final FeedAlarmFacade feedAlarmFacade;

    private final S3Service s3Service;

    // 일기 피드백 요청
    @Transactional
    public DiaryRes createDiaryWithFeedback(
            Long userId,
            String originalText,
            LocalDate writtenDate,
            CreateDiaryReq.ImageRef imageRef,
            ZoneId userZone
    ) {
        Diary diary = createDiary(userId, originalText, writtenDate, imageRef, userZone, false);
        return new DiaryRes(diary.getId(), diary.getIsAdWatched(), userProfileFacade.getProfileByUserId(userId).getTotalDiaries());
    }

    // [스트릭 부활 전용] 일기 피드백 요청
    @Transactional
    public DiaryRes createRecoveryDiaryWithFeedback(
            Long userId,
            String originalText,
            LocalDate writtenDate,
            CreateDiaryReq.ImageRef imageRef,
            ZoneId userZone
    ) {
        // 티켓 검증 - 유저가 해당 날짜에 광고 보고 발급받은 is_used = false 상태의 RecoveryTicket이 존재하는지
        RecoveryTicket ticket = recoveryTicketFacade.getValidTicket(userId, writtenDate);

        Diary diary = createDiary(userId, originalText, writtenDate, imageRef, userZone, true);

        // 티켓 사용 처리 - 일기 작성 완료 시 해당 티켓을 is_used = true로 변경
        ticket.markIsUsed();

        return new DiaryRes(diary.getId(), diary.getIsAdWatched(), userProfileFacade.getProfileByUserId(userId).getTotalDiaries());
    }

    private Diary createDiary(
            Long userId, String originalText, LocalDate writtenDate,
            CreateDiaryReq.ImageRef imageRef, ZoneId userZone,
            boolean isRecovery
    ) {
        User user = userFacade.getUserById(userId);

        user.updatePrimaryTimezone(userZone);
        diaryFacade.validateNotExists(user, writtenDate);

        // 삭제한 날짜는 기록 살리기로만 작성 가능
        if (!isRecovery) {
            validateNotDeletedDate(userId, writtenDate);
        }

        validateImagePurpose(imageRef);
        validateNoNullCharacter(originalText);

        GptFeedbackResponse ai = requestFeedback(originalText);
        validateFeedbackLength(ai.feedbackList());

        // AI 응답과 검증이 끝난 뒤 이미지 이동 (실패 후 재요청 시 tmp 이미지 유실 방지)
        String fileKey = bindDiaryImageIfPresent(userId, writtenDate, imageRef);

        Diary diary = diaryFacade.saveDiary(
                user,
                originalText,
                ai.rewriteText(),
                fileKey,
                writtenDate,
                userZone,
                isRecovery
        );

        saveFeedbacks(diary, ai.feedbackList());
        saveRecommends(diary, ai.phraseList());

        return diary;
    }

    private void validateNotDeletedDate(final Long userId, final LocalDate writtenDate) {
        if (userCalendarFacade.getStatusByUserIdAndDate(userId, writtenDate) == WriteStatus.DELETED) {
            throw new DiaryRecoveryRequiredException(DiaryApiErrorCode.RECOVERY_REQUIRED);
        }
    }
    private void validateImagePurpose(CreateDiaryReq.ImageRef imageRef) {
        if (imageRef != null && imageRef.purpose() != Purpose.DIARY_IMAGE) {
            throw new DiaryImagePurposeMismatchException(DiaryApiErrorCode.IMAGE_PURPOSE_INVALID);
        }
    }

    private String bindDiaryImageIfPresent(Long userId, LocalDate writtenDate, CreateDiaryReq.ImageRef imageRef) {
        if (imageRef == null) return null;
        return s3Service.bindDiaryImage(userId, imageRef.fileKey(), writtenDate);
    }

    // PostgreSQL은 NUL 문자를 저장할 수 없어 재요청해도 실패하므로 AI 호출 전에 차단
    private void validateNoNullCharacter(String originalText) {
        if (originalText.indexOf('\u0000') >= 0) {
            throw new DiaryFeedbackFailedException(DiaryApiErrorCode.INVALID_CHARACTER);
        }
    }

    private GptFeedbackResponse requestFeedback(String originalText) {
        try {
            return openAiService.getDiaryFeedback(DiaryFeedbackPrompt.PROMPT, originalText);
        } catch (GptResponseParsingException e) {
            if (containsQuote(originalText)) {
                throw new DiaryFeedbackFailedException(DiaryApiErrorCode.INVALID_CHARACTER);
            }
            throw e;
        }
    }

    private boolean containsQuote(String text) {
        return text.indexOf('"') >= 0 || text.indexOf('\u201C') >= 0 || text.indexOf('\u201D') >= 0;
    }

    // DB 저장 전에 길이를 검사해 원인별 코드를 반환하고, 이미지 이동 전에 실패하도록 함
    private void validateFeedbackLength(List<GptFeedbackResponse.Feedback> feedbackList) {
        for (GptFeedbackResponse.Feedback feedback : feedbackList) {
            if (exceedsMaxLength(feedback.original()) || exceedsMaxLength(feedback.rewrite())) {
                throw new DiaryFeedbackFailedException(DiaryApiErrorCode.FEEDBACK_SENTENCE_TOO_LONG);
            }
            // 설명이 긴 건 유저가 해결할 수 없어 '다시 요청하기'로 처리
            if (exceedsMaxLength(feedback.explain())) {
                throw new GptServerInvalidResponseException(OpenAIErrorCode.GPT_SERVER_INVALID_RESPONSE);
            }
        }
    }

    private boolean exceedsMaxLength(String text) {
        return text != null && text.length() > MAX_FEEDBACK_SENTENCE_LENGTH;
    }

    private void saveFeedbacks(Diary diary, List<GptFeedbackResponse.Feedback> feedbackList) {
        feedbackList.stream()
                .map(f -> DiaryFeedback.create(diary, f.original(), f.rewrite(), f.explain()))
                .forEach(diaryFeedbackService::saveFeedback);
    }

    private void saveRecommends(Diary diary, List<GptFeedbackResponse.Phrase> phraseList) {
        phraseList.stream()
                .map(p -> Recommend.create(
                        diary,
                        p.phrase(),
                        String.join(",", p.phraseType()),
                        p.explanation(),
                        p.reason()
                ))
                .forEach(recommendService::saveRecommend);
    }

    // 일기 상세조회
    public DiaryDetailsRes getDiaryDetails(final Long userId, final Long diaryId) {
        diaryFacade.validateReadable(userId, diaryId);

        Diary diary = diaryFacade.getDiaryById(diaryId);

        String originalText = diary.getOriginalText();
        String rewriteText = diary.getRewriteText();
        String imageKey = diary.getImageUrl();

        String imageUrl = s3Service.toPublicUrl(imageKey);

        String date = String.valueOf(diary.getWrittenDate());

        List<DiaryDetailsRes.DiffRange> diffRanges = diaryDiffService.extractDiffRanges(originalText, rewriteText);

        return DiaryDetailsRes.builder()
                .date(date)
                .originalText(originalText)
                .rewriteText(rewriteText)
                .diffRanges(diffRanges)
                .imageUrl(imageUrl)
                .isPublished(diary.getIsPublic())
                .isAdWatched(diary.getIsAdWatched())
                .build();
    }

    @Transactional
    public void publishDiary(final Long userId, final Long diaryId) {
        diaryFacade.publish(userId, diaryId);
    }

    @Transactional
    public void unpublishDiary(final Long userId, final Long diaryId) {
        diaryFacade.unpublish(userId, diaryId);

        likedDiaryFacade.unlikeAllOfDiary(diaryId);

    }

    @Transactional
    public void markAdWatched(final Long userId, final Long diaryId) {
        diaryFacade.markAdWatched(userId, diaryId);
    }

    // 일기 삭제
    @Transactional
    public void deleteDiary(final Long userId, final Long diaryId, final ZoneId userZone) {
        diaryFacade.validateDiaryOwnership(userId, diaryId);

        // 아래 bulk 쿼리가 영속성 컨텍스트를 비우므로 필요한 값을 먼저 보관
        Diary diary = diaryFacade.getDiaryById(diaryId);
        LocalDate writtenDate = diary.getWrittenDate();
        String imageKey = diary.getImageUrl();

        // 공감, 공감 알림, 일기 삭제
        likedDiaryFacade.unlikeAllOfDiary(diaryId);
        feedAlarmFacade.deleteLikeDiaryAlarms(userId, diaryId);
        diaryFacade.deleteDiary(diaryId);

        // 재발급 시 유니크 제약 충돌 방지 (횟수 환급 없음)
        recoveryTicketFacade.deleteUsedTicket(userId, writtenDate);

        // 캘린더 상태를 기준으로 재계산하므로 markDeleted 이후 호출
        userCalendarFacade.markDeleted(userId, writtenDate);
        userProfileFacade.syncStreak(userId, userZone);

        deleteImageAfterCommit(imageKey);
    }

    private void deleteImageAfterCommit(final String imageKey) {
        if (imageKey == null || imageKey.isBlank()) return;

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    s3Service.deleteObject(imageKey);
                } catch (RuntimeException e) {
                    log.error("일기 이미지 삭제 실패 imageKey={}", imageKey, e);
                }
            }
        });
    }
}
