package org.sopt.controller.recoveryticket.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.sopt.controller.recoveryticket.exception.InvalidRecoveryTargetDateException;
import org.sopt.controller.recoveryticket.exception.NoRecoveryChancesLeftException;
import org.sopt.controller.recoveryticket.exception.RecoveryTicketAlreadyIssuedException;
import org.sopt.diary.exception.DiaryAlreadyWrittenException;
import org.sopt.diary.exception.DiaryCoreErrorCode;
import org.sopt.diary.facade.DiaryFacade;
import org.sopt.recoveryticket.domain.RecoveryTicket;
import org.sopt.recoveryticket.facade.RecoveryTicketFacade;
import org.sopt.user.domain.User;
import org.sopt.user.facade.UserFacade;
import org.sopt.usercalendar.domain.WriteStatus;
import org.sopt.usercalendar.facade.UserCalendarFacade;
import org.sopt.userprofile.domain.UserProfile;

import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecoveryTicketServiceTest {

    @Mock
    private UserFacade userFacade;

    @Mock
    private DiaryFacade diaryFacade;

    @Mock
    private RecoveryTicketFacade recoveryTicketFacade;

    @Mock
    private UserCalendarFacade userCalendarFacade;

    @InjectMocks
    private RecoveryTicketService recoveryTicketService;

    private static final Long USER_ID = 1L;
    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

    private LocalDate today;
    private UserProfile profile;
    private User user;

    @BeforeEach
    void setUp() {
        today = LocalDate.now(ZONE);
        user = User.ref(USER_ID);
        profile = UserProfile.create(user, "tester", null); // 기록 살리기 기회 3회
        user.setUserProfile(profile);
    }

    // ─── 발급 성공 ───────────────────────────────────────────────────────────────

    @Test
    void 삭제한_오늘은_발급된다() {
        // given
        givenStatus(today, WriteStatus.DELETED);
        givenUser();

        // when
        issue(today);

        // then
        assertIssued();
    }

    @Test
    void 삭제한_어제는_발급된다() {
        // given
        LocalDate yesterday = today.minusDays(1);
        givenStatus(yesterday, WriteStatus.DELETED);
        givenUser();

        // when
        issue(yesterday);

        // then
        assertIssued();
    }

    @Test
    void 그제는_삭제_여부와_관계없이_발급된다() {
        // given
        givenUser();

        // when
        issue(today.minusDays(2));

        // then
        assertIssued();
        verifyNoInteractions(userCalendarFacade);
    }

    // ─── 날짜 조건 실패 ──────────────────────────────────────────────────────────

    @Test
    void 작성하지_않은_오늘은_발급할_수_없다() {
        // given
        givenStatus(today, WriteStatus.NONE);

        // when & then
        assertInvalidDate(today);
    }

    @Test
    void 작성하지_않은_어제는_발급할_수_없다() {
        // given
        LocalDate yesterday = today.minusDays(1);
        givenStatus(yesterday, WriteStatus.NONE);

        // when & then
        assertInvalidDate(yesterday);
    }

    @Test
    void 이미_작성한_오늘은_발급할_수_없다() {
        // given
        givenStatus(today, WriteStatus.WRITTEN);

        // when & then
        assertInvalidDate(today);
    }

    @Test
    void 미래_날짜는_발급할_수_없다() {
        // given
        LocalDate tomorrow = today.plusDays(1);

        // when & then
        assertInvalidDate(tomorrow);
        verifyNoInteractions(userCalendarFacade);
    }

    // ─── 그 외 조건 실패 ─────────────────────────────────────────────────────────

    @Test
    void 남은_기회가_없으면_삭제한_날짜도_발급할_수_없다() {
        // given
        givenStatus(today, WriteStatus.DELETED);
        givenUser();
        for (int i = 0; i < 3; i++) profile.decreaseRecoveryChanceCount();

        // when & then
        assertThatThrownBy(() -> issue(today)).isInstanceOf(NoRecoveryChancesLeftException.class);
        verifyNoInteractions(recoveryTicketFacade);
    }

    @Test
    void 일기가_이미_있으면_발급할_수_없고_기회도_차감되지_않는다() {
        // given
        LocalDate targetDate = today.minusDays(2);
        givenUser();
        doThrow(new DiaryAlreadyWrittenException(DiaryCoreErrorCode.ALREADY_WRITTEN_DIARY))
                .when(diaryFacade).validateNotExists(user, targetDate);

        // when & then
        assertThatThrownBy(() -> issue(targetDate)).isInstanceOf(DiaryAlreadyWrittenException.class);
        assertNotIssued();
    }

    @Test
    void 미사용_티켓이_있으면_중복_발급할_수_없고_기회도_차감되지_않는다() {
        // given
        givenStatus(today, WriteStatus.DELETED);
        givenUser();
        when(recoveryTicketFacade.existsValidTicket(USER_ID, today)).thenReturn(true);

        // when & then
        assertThatThrownBy(() -> issue(today)).isInstanceOf(RecoveryTicketAlreadyIssuedException.class);
        assertNotIssued();
    }

    // ─── 헬퍼 ────────────────────────────────────────────────────────────────────

    private void givenUser() {
        when(userFacade.getUserById(USER_ID)).thenReturn(user);
    }

    private void givenStatus(LocalDate date, WriteStatus status) {
        when(userCalendarFacade.getStatusByUserIdAndDate(USER_ID, date)).thenReturn(status);
    }

    private void issue(LocalDate date) {
        recoveryTicketService.issueRecoveryTicket(USER_ID, date.toString(), ZONE);
    }

    private void assertIssued() {
        verify(recoveryTicketFacade).save(any(RecoveryTicket.class));
        assertThat(profile.getRecoveryChanceCount()).isEqualTo(2);
    }

    private void assertNotIssued() {
        verify(recoveryTicketFacade, never()).save(any());
        assertThat(profile.getRecoveryChanceCount()).isEqualTo(3);
    }

    private void assertInvalidDate(LocalDate date) {
        assertThatThrownBy(() -> issue(date)).isInstanceOf(InvalidRecoveryTargetDateException.class);
        assertNotIssued();
    }
}
