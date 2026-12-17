package org.sopt.controller.wrapup.service;

import lombok.RequiredArgsConstructor;
import org.sopt.aws.s3.service.S3Service;
import org.sopt.controller.wrapup.dto.WrapUpRes;
import org.sopt.controller.wrapup.exception.InvalidTimeCapsuleContentException;
import org.sopt.controller.wrapup.exception.WrapUpApiErrorCode;
import org.sopt.controller.wrapup.type.DiaryType;
import org.sopt.controller.wrapup.type.TimeType;
import org.sopt.diary.facade.DiaryFacade;
import org.sopt.timecapsule.domain.TimeCapsule;
import org.sopt.timecapsule.domain.TimeCapsuleTableConstants;
import org.sopt.timecapsule.facade.TimeCapsuleFacade;
import org.sopt.user.domain.User;
import org.sopt.user.facade.UserFacade;
import org.sopt.voca.facade.VocaFacade;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WrapUpService {

    private static final int YEAR = 2026;
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final UserFacade userFacade;
    private final DiaryFacade diaryFacade;
    private final VocaFacade vocaFacade;
    private final TimeCapsuleFacade timeCapsuleFacade;
    private final S3Service s3Service;
    private final WrapUpPeriodValidator wrapUpPeriodValidator;

    public WrapUpRes getWrapUp(final Long userId) {
        wrapUpPeriodValidator.validateOpen(Instant.now());

        User user = userFacade.getUserById(userId);
        ZoneId userZone = user.getZoneIdOrDefault();

        List<WrapUpDiary> diaries = diaryFacade.getDiariesByDateRange(
                        userId, LocalDate.of(YEAR, 1, 1), LocalDate.of(YEAR, 12, 31))
                .stream()
                .map(diary -> WrapUpDiary.of(diary, userZone))
                .toList();

        long entries = diaries.size();
        WrapUpRes.Numbers numbers = new WrapUpRes.Numbers(
                entries,
                WrapUpCalculator.letters(diaries),
                WrapUpCalculator.longestStreak(diaries),
                countVocab(userId, userZone)
        );

        return new WrapUpRes(
                user.getUserProfile().getNickname(),
                DiaryType.from(entries),
                numbers,
                toWritingTime(diaries),
                WrapUpCalculator.firstDiary(diaries).map(this::toDiaryCard).orElse(null),
                WrapUpCalculator.longestDiary(diaries).map(this::toDiaryCard).orElse(null),
                toTimeCapsule(userId, userZone)
        );
    }

    @Transactional
    public void sealTimeCapsule(final Long userId, final String content) {
        wrapUpPeriodValidator.validateOpen(Instant.now());
        validateTimeCapsuleContent(content);

        User user = userFacade.getUserById(userId);
        timeCapsuleFacade.seal(user, YEAR, content);
    }

    // 회원 현지 시간 기준 해당 연도에 저장한 표현 수. voca.created_at은 UTC로 저장되므로 경계를 UTC로 바꿔 비교함
    private long countVocab(final Long userId, final ZoneId userZone) {
        LocalDateTime start = toUtc(LocalDate.of(YEAR, 1, 1), userZone);
        LocalDateTime end = toUtc(LocalDate.of(YEAR + 1, 1, 1), userZone);
        return vocaFacade.countSavedBetween(userId, start, end);
    }

    private LocalDateTime toUtc(final LocalDate date, final ZoneId userZone) {
        return date.atStartOfDay(userZone).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }

    private WrapUpRes.WritingTime toWritingTime(final List<WrapUpDiary> diaries) {
        if (diaries.isEmpty()) return null;

        LocalTime averageTime = WrapUpCalculator.averageTime(diaries).orElseThrow();
        WrapUpDiary latest = WrapUpCalculator.latestDiary(diaries).orElseThrow();

        return new WrapUpRes.WritingTime(
                TimeType.from(averageTime),
                averageTime.format(TIME_FORMATTER),
                new WrapUpRes.LatestDiaryCard(
                        latest.diaryId(),
                        latest.writtenDate().toString(),
                        latest.originalText(),
                        s3Service.toPublicUrl(latest.imageKey()),
                        latest.savedAt().format(TIME_FORMATTER)
                )
        );
    }

    private WrapUpRes.DiaryCard toDiaryCard(final WrapUpDiary diary) {
        return new WrapUpRes.DiaryCard(
                diary.diaryId(),
                diary.writtenDate().toString(),
                diary.originalText(),
                s3Service.toPublicUrl(diary.imageKey())
        );
    }

    // 타임캡슐 내용은 2027 결산에서 공개하므로 작성 여부와 작성 시각만 내려줌
    private WrapUpRes.TimeCapsule toTimeCapsule(final Long userId, final ZoneId userZone) {
        return timeCapsuleFacade.findTimeCapsule(userId, YEAR)
                .map(capsule -> new WrapUpRes.TimeCapsule(true, toLocalDateTimeString(capsule, userZone)))
                .orElse(new WrapUpRes.TimeCapsule(false, null));
    }

    private String toLocalDateTimeString(final TimeCapsule capsule, final ZoneId userZone) {
        return capsule.getCreatedAt()
                .atOffset(ZoneOffset.UTC)
                .atZoneSameInstant(userZone)
                .format(DATE_TIME_FORMATTER);
    }

    // 공백만 있거나 300자(코드 포인트 기준)를 넘으면 실패
    // NUL 문자는 PostgreSQL이 저장을 거부해 500이 되므로 미리 막음
    private void validateTimeCapsuleContent(final String content) {
        if (content == null || content.isBlank()
                || content.indexOf('\u0000') >= 0
                || content.codePointCount(0, content.length()) > TimeCapsuleTableConstants.CONTENT_MAX_LENGTH) {
            throw new InvalidTimeCapsuleContentException(WrapUpApiErrorCode.INVALID_TIME_CAPSULE_CONTENT);
        }
    }
}
