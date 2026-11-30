package org.sopt.controller.diary.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.sopt.aws.s3.service.S3Service;
import org.sopt.controller.diary.exception.DiaryRecoveryRequiredException;
import org.sopt.controller.diaryfeedback.service.DiaryFeedbackService;
import org.sopt.controller.recommend.service.RecommendService;
import org.sopt.diary.domain.Diary;
import org.sopt.diary.exception.DiaryCoreErrorCode;
import org.sopt.diary.exception.DiaryForbiddenException;
import org.sopt.diary.facade.DiaryFacade;
import org.sopt.diaryfeedback.diff.service.DiaryDiffService;
import org.sopt.feedalarm.facade.FeedAlarmFacade;
import org.sopt.likeddiary.facade.LikedDiaryFacade;
import org.sopt.openai.OpenAIService;
import org.sopt.openai.dto.res.GptFeedbackResponse;
import org.sopt.recoveryticket.domain.RecoveryTicket;
import org.sopt.recoveryticket.facade.RecoveryTicketFacade;
import org.sopt.user.domain.User;
import org.sopt.user.facade.UserFacade;
import org.sopt.usercalendar.domain.WriteStatus;
import org.sopt.usercalendar.facade.UserCalendarFacade;
import org.sopt.userprofile.domain.UserProfile;
import org.sopt.userprofile.facade.UserProfileFacade;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DiaryServiceTest {

    @Mock
    private UserFacade userFacade;
    @Mock
    private DiaryFacade diaryFacade;
    @Mock
    private LikedDiaryFacade likedDiaryFacade;
    @Mock
    private OpenAIService openAiService;
    @Mock
    private DiaryFeedbackService diaryFeedbackService;
    @Mock
    private RecommendService recommendService;
    @Mock
    private DiaryDiffService diaryDiffService;
    @Mock
    private RecoveryTicketFacade recoveryTicketFacade;
    @Mock
    private UserProfileFacade userProfileFacade;
    @Mock
    private UserCalendarFacade userCalendarFacade;
    @Mock
    private FeedAlarmFacade feedAlarmFacade;
    @Mock
    private S3Service s3Service;

    @InjectMocks
    private DiaryService diaryService;

    private static final Long USER_ID = 1L;
    private static final Long DIARY_ID = 100L;
    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDate WRITTEN_DATE = LocalDate.of(2026, 11, 30);
    private static final String TEXT = "I went to the park today.";
    private static final String IMAGE_KEY = "dev/users/1/images/diaries/2026-11-30/a.png";

    private User user;

    @BeforeEach
    void setUp() {
        user = User.ref(USER_ID);
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void tearDown() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    // ─── 일기 삭제 ───────────────────────────────────────────────────────────────

    @Test
    void 일기_삭제_시_캘린더를_변경한_뒤_스트릭을_재계산한다() {
        // given
        givenDiary(null);

        // when
        diaryService.deleteDiary(USER_ID, DIARY_ID, ZONE);

        // then
        InOrder inOrder = inOrder(diaryFacade, userCalendarFacade, userProfileFacade);
        inOrder.verify(diaryFacade).validateDiaryOwnership(USER_ID, DIARY_ID);
        inOrder.verify(diaryFacade).deleteDiary(DIARY_ID);
        inOrder.verify(userCalendarFacade).markDeleted(USER_ID, WRITTEN_DATE);
        inOrder.verify(userProfileFacade).syncStreak(USER_ID, ZONE);
    }

    @Test
    void 일기_삭제_시_공감과_알림과_사용된_티켓을_삭제한다() {
        // given
        givenDiary(null);

        // when
        diaryService.deleteDiary(USER_ID, DIARY_ID, ZONE);

        // then
        verify(likedDiaryFacade).unlikeAllOfDiary(DIARY_ID);
        verify(feedAlarmFacade).deleteLikeDiaryAlarms(USER_ID, DIARY_ID);
        verify(recoveryTicketFacade).deleteUsedTicket(USER_ID, WRITTEN_DATE);
    }

    @Test
    void 본인_일기가_아니면_아무것도_삭제하지_않는다() {
        // given
        doThrow(new DiaryForbiddenException(DiaryCoreErrorCode.DIARY_FORBIDDEN))
                .when(diaryFacade).validateDiaryOwnership(USER_ID, DIARY_ID);

        // when & then
        assertThatThrownBy(() -> diaryService.deleteDiary(USER_ID, DIARY_ID, ZONE))
                .isInstanceOf(DiaryForbiddenException.class);
        verify(diaryFacade, never()).deleteDiary(DIARY_ID);
        verifyNoInteractions(likedDiaryFacade, feedAlarmFacade, recoveryTicketFacade,
                userCalendarFacade, userProfileFacade, s3Service);
    }

    @Test
    void 이미지는_커밋된_이후에_삭제한다() {
        // given
        givenDiary(IMAGE_KEY);

        // when
        diaryService.deleteDiary(USER_ID, DIARY_ID, ZONE);

        // then
        verifyNoInteractions(s3Service);
        commit();
        verify(s3Service).deleteObject(IMAGE_KEY);
    }

    @Test
    void 이미지가_없으면_S3를_호출하지_않는다() {
        // given
        givenDiary(null);

        // when
        diaryService.deleteDiary(USER_ID, DIARY_ID, ZONE);
        commit();

        // then
        verifyNoInteractions(s3Service);
    }

    @Test
    void 이미지_삭제에_실패해도_예외가_전파되지_않는다() {
        // given
        givenDiary(IMAGE_KEY);
        doThrow(new RuntimeException("S3 error")).when(s3Service).deleteObject(IMAGE_KEY);

        // when
        diaryService.deleteDiary(USER_ID, DIARY_ID, ZONE);

        // then
        assertThatCode(this::commit).doesNotThrowAnyException();
        verify(s3Service).deleteObject(IMAGE_KEY);
    }

    // ─── 일기 작성 ───────────────────────────────────────────────────────────────

    @Test
    void 삭제한_날짜에는_일반_작성을_할_수_없고_AI도_호출하지_않는다() {
        // given
        when(userFacade.getUserById(USER_ID)).thenReturn(user);
        givenStatus(WriteStatus.DELETED);

        // when & then
        assertThatThrownBy(() -> diaryService.createDiaryWithFeedback(USER_ID, TEXT, WRITTEN_DATE, null, ZONE))
                .isInstanceOf(DiaryRecoveryRequiredException.class);
        verifyNoInteractions(openAiService, s3Service);
        verify(diaryFacade, never()).saveDiary(any(), any(), any(), any(), any(), any(), eq(false));
    }

    @Test
    void 삭제하지_않은_날짜에는_일반_작성을_할_수_있다() {
        // given
        givenStatus(WriteStatus.NONE);
        givenWritable(false);

        // when
        diaryService.createDiaryWithFeedback(USER_ID, TEXT, WRITTEN_DATE, null, ZONE);

        // then
        verify(diaryFacade).saveDiary(user, TEXT, TEXT, null, WRITTEN_DATE, ZONE, false);
    }

    @Test
    void 기록_살리기는_삭제_여부를_확인하지_않고_작성되며_티켓이_사용_처리된다() {
        // given
        RecoveryTicket ticket = RecoveryTicket.create(user, WRITTEN_DATE);
        when(recoveryTicketFacade.getValidTicket(USER_ID, WRITTEN_DATE)).thenReturn(ticket);
        givenWritable(true);

        // when
        diaryService.createRecoveryDiaryWithFeedback(USER_ID, TEXT, WRITTEN_DATE, null, ZONE);

        // then
        verify(diaryFacade).saveDiary(user, TEXT, TEXT, null, WRITTEN_DATE, ZONE, true);
        verifyNoInteractions(userCalendarFacade);
        assertThat(ticket.getIsUsed()).isTrue();
    }

    // ─── 헬퍼 ────────────────────────────────────────────────────────────────────

    private void givenDiary(String imageKey) {
        when(diaryFacade.getDiaryById(DIARY_ID))
                .thenReturn(Diary.create(user, TEXT, TEXT, imageKey, WRITTEN_DATE, false));
    }

    private void givenStatus(WriteStatus status) {
        when(userCalendarFacade.getStatusByUserIdAndDate(USER_ID, WRITTEN_DATE)).thenReturn(status);
    }

    private void givenWritable(boolean isRecovery) {
        when(userFacade.getUserById(USER_ID)).thenReturn(user);
        when(openAiService.getDiaryFeedback(anyString(), eq(TEXT)))
                .thenReturn(new GptFeedbackResponse(TEXT, List.of(), List.of()));
        when(diaryFacade.saveDiary(user, TEXT, TEXT, null, WRITTEN_DATE, ZONE, isRecovery))
                .thenReturn(Diary.create(user, TEXT, TEXT, null, WRITTEN_DATE, isRecovery));
        when(userProfileFacade.getProfileByUserId(USER_ID))
                .thenReturn(UserProfile.create(user, "tester", null));
    }

    private void commit() {
        TransactionSynchronizationManager.getSynchronizations()
                .forEach(TransactionSynchronization::afterCommit);
    }
}
