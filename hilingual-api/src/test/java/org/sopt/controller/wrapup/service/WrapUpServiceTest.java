package org.sopt.controller.wrapup.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.sopt.aws.s3.service.S3Service;
import org.sopt.controller.wrapup.dto.WrapUpRes;
import org.sopt.controller.wrapup.exception.InvalidTimeCapsuleContentException;
import org.sopt.controller.wrapup.exception.WrapUpApiErrorCode;
import org.sopt.controller.wrapup.exception.WrapUpNotOpenException;
import org.sopt.controller.wrapup.type.DiaryType;
import org.sopt.controller.wrapup.type.TimeType;
import org.sopt.diary.domain.Diary;
import org.sopt.diary.facade.DiaryFacade;
import org.sopt.timecapsule.domain.TimeCapsule;
import org.sopt.timecapsule.facade.TimeCapsuleFacade;
import org.sopt.user.domain.User;
import org.sopt.user.facade.UserFacade;
import org.sopt.userprofile.domain.UserProfile;
import org.sopt.voca.facade.VocaFacade;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WrapUpServiceTest {

    @Mock
    private UserFacade userFacade;

    @Mock
    private DiaryFacade diaryFacade;

    @Mock
    private VocaFacade vocaFacade;

    @Mock
    private TimeCapsuleFacade timeCapsuleFacade;

    @Mock
    private S3Service s3Service;

    @Mock
    private WrapUpPeriodValidator wrapUpPeriodValidator;

    @InjectMocks
    private WrapUpService wrapUpService;

    private static final Long USER_ID = 1L;

    private User user;

    @BeforeEach
    void setUp() {
        user = User.ref(USER_ID);
        user.setPrimaryTimezone("Asia/Seoul");
        user.setUserProfile(UserProfile.create(user, "tester", null));
    }

    // ─── 연말결산 조회 ───────────────────────────────────────────────────────────

    @Test
    void 일기가_없으면_숫자는_0이고_일기_카드는_null이다() {
        givenDiaries(List.of());
        given2026Vocab(0L);
        when(timeCapsuleFacade.findTimeCapsule(USER_ID, 2026)).thenReturn(Optional.empty());

        WrapUpRes res = wrapUpService.getWrapUp(USER_ID);

        assertThat(res.nickname()).isEqualTo("tester");
        assertThat(res.diaryType()).isEqualTo(DiaryType.FRESH_START);
        assertThat(res.numbers()).isEqualTo(new WrapUpRes.Numbers(0, 0, 0, 0));
        assertThat(res.writingTime()).isNull();
        assertThat(res.firstDiary()).isNull();
        assertThat(res.longestDiary()).isNull();
        assertThat(res.timeCapsule()).isEqualTo(new WrapUpRes.TimeCapsule(false, null));
    }

    @Test
    void 저장_시각은_UTC를_회원_현지_시각으로_바꿔_계산한다() {
        // UTC 14:30 = KST 23:30
        Diary diary = diary(10L, "2026-03-01", "hello", LocalDateTime.of(2026, 3, 1, 14, 30));
        givenDiaries(List.of(diary));
        given2026Vocab(3L);
        when(timeCapsuleFacade.findTimeCapsule(USER_ID, 2026)).thenReturn(Optional.empty());

        WrapUpRes res = wrapUpService.getWrapUp(USER_ID);

        assertThat(res.writingTime().averageTime()).isEqualTo("23:30");
        assertThat(res.writingTime().timeType()).isEqualTo(TimeType.NIGHT_OWL);
        assertThat(res.writingTime().latestDiary().savedTime()).isEqualTo("23:30");
        assertThat(res.numbers()).isEqualTo(new WrapUpRes.Numbers(1, 5, 1, 3));
        assertThat(res.firstDiary().diaryId()).isEqualTo(10L);
        assertThat(res.longestDiary().diaryId()).isEqualTo(10L);
    }

    @Test
    void 단어장은_회원_현지_시간_기준_2026년_경계를_UTC로_바꿔_센다() {
        givenDiaries(List.of());
        when(timeCapsuleFacade.findTimeCapsule(USER_ID, 2026)).thenReturn(Optional.empty());
        when(vocaFacade.countSavedBetween(any(), any(), any())).thenReturn(0L);

        wrapUpService.getWrapUp(USER_ID);

        // KST 2026-01-01 00:00 = UTC 2025-12-31 15:00
        verify(vocaFacade).countSavedBetween(
                USER_ID,
                LocalDateTime.of(2025, 12, 31, 15, 0),
                LocalDateTime.of(2026, 12, 31, 15, 0)
        );
    }

    @Test
    void 타임캡슐을_작성했으면_작성_시각을_현지_시각으로_내려준다() {
        givenDiaries(List.of());
        given2026Vocab(0L);
        TimeCapsule capsule = TimeCapsule.create(user, 2026, "hello");
        ReflectionTestUtils.setField(capsule, "createdAt", LocalDateTime.of(2026, 12, 20, 12, 30)); // UTC
        when(timeCapsuleFacade.findTimeCapsule(USER_ID, 2026)).thenReturn(Optional.of(capsule));

        WrapUpRes res = wrapUpService.getWrapUp(USER_ID);

        assertThat(res.timeCapsule()).isEqualTo(new WrapUpRes.TimeCapsule(true, "2026-12-20T21:30:00"));
    }

    @Test
    void 노출_기간이_아니면_조회할_수_없다() {
        doThrow(new WrapUpNotOpenException(WrapUpApiErrorCode.WRAP_UP_NOT_OPEN))
                .when(wrapUpPeriodValidator).validateOpen(any());

        assertThatThrownBy(() -> wrapUpService.getWrapUp(USER_ID))
                .isInstanceOf(WrapUpNotOpenException.class);
        verifyNoInteractions(diaryFacade);
    }

    // ─── 타임캡슐 작성 ───────────────────────────────────────────────────────────

    @Test
    void 내용이_300자면_작성된다() {
        when(userFacade.getUserById(USER_ID)).thenReturn(user);
        String content = "a".repeat(300);

        wrapUpService.sealTimeCapsule(USER_ID, content);

        verify(timeCapsuleFacade).seal(user, 2026, content);
    }

    @Test
    void 내용이_301자면_작성할_수_없다() {
        assertInvalidContent("a".repeat(301));
    }

    @Test
    void 공백만_있으면_작성할_수_없다() {
        assertInvalidContent("   \n\t ");
    }

    @Test
    void NUL_문자가_있으면_작성할_수_없다() {
        assertInvalidContent("hello\u0000world");
    }

    @Test
    void 내용이_없으면_작성할_수_없다() {
        assertInvalidContent(null);
    }

    @Test
    void 노출_기간이_아니면_작성할_수_없다() {
        doThrow(new WrapUpNotOpenException(WrapUpApiErrorCode.WRAP_UP_NOT_OPEN))
                .when(wrapUpPeriodValidator).validateOpen(any());

        assertThatThrownBy(() -> wrapUpService.sealTimeCapsule(USER_ID, "hello"))
                .isInstanceOf(WrapUpNotOpenException.class);
        verifyNoInteractions(timeCapsuleFacade);
    }

    // ─── helper ──────────────────────────────────────────────────────────────────

    private void assertInvalidContent(String content) {
        assertThatThrownBy(() -> wrapUpService.sealTimeCapsule(USER_ID, content))
                .isInstanceOf(InvalidTimeCapsuleContentException.class);
        verify(timeCapsuleFacade, never()).seal(any(), anyInt(), anyString());
    }

    private void givenDiaries(List<Diary> diaries) {
        when(userFacade.getUserById(USER_ID)).thenReturn(user);
        when(diaryFacade.getDiariesByDateRange(USER_ID, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(diaries);
    }

    private void given2026Vocab(long count) {
        when(vocaFacade.countSavedBetween(eq(USER_ID), any(), any())).thenReturn(count);
    }

    private Diary diary(Long id, String writtenDate, String text, LocalDateTime createdAtUtc) {
        Diary diary = Diary.create(user, text, text, null, LocalDate.parse(writtenDate), false);
        ReflectionTestUtils.setField(diary, "id", id);
        ReflectionTestUtils.setField(diary, "createdAt", createdAtUtc);
        return diary;
    }
}
