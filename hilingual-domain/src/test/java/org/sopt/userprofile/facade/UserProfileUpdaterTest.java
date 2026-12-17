package org.sopt.userprofile.facade;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.sopt.user.domain.User;
import org.sopt.usercalendar.domain.WriteStatus;
import org.sopt.usercalendar.facade.UserCalendarFacade;
import org.sopt.userprofile.domain.UserProfile;
import org.sopt.userprofile.repository.UserProfileRepository;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserProfileUpdaterTest {

    @Mock
    private UserCalendarFacade userCalendarFacade;

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private UserProfileRetriever userProfileRetriever;

    @InjectMocks
    private UserProfileUpdater userProfileUpdater;

    private static final Long USER_ID = 1L;
    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

    private LocalDate today;
    private UserProfile profile;
    private Map<LocalDate, WriteStatus> calendar;

    @BeforeEach
    void setUp() {
        today = LocalDate.now(ZONE);
        User user = User.ref(USER_ID);
        profile = UserProfile.create(user, "tester", null);
        calendar = new HashMap<>();

        when(userProfileRetriever.findByUserId(USER_ID)).thenReturn(profile);
        when(userCalendarFacade.getStatus(any(User.class), any(LocalDate.class)))
                .thenAnswer(i -> calendar.getOrDefault(i.<LocalDate>getArgument(1), WriteStatus.NONE));
        when(userCalendarFacade.countWritten(USER_ID))
                .thenAnswer(i -> calendar.values().stream()
                        .filter(s -> s == WriteStatus.WRITTEN || s == WriteStatus.RECOVERED)
                        .count());
    }

    // ─── 삭제 후 재계산 (syncStreak) ─────────────────────────────────────────────

    @Test
    void 오늘_일기를_삭제하면_어제까지의_연속으로_계산된다() {
        // given
        givenWritten(0, 1, 2);
        givenDeleted(0);

        // when
        userProfileUpdater.syncStreak(USER_ID, ZONE);

        // then
        assertStreakAndTotal(2, 2);
    }

    @Test
    void 어제_일기를_삭제하면_48시간_유예로_그제까지의_연속이_유지된다() {
        // given
        givenWritten(0, 1, 2, 3);
        givenDeleted(1);

        // when
        userProfileUpdater.syncStreak(USER_ID, ZONE);

        // then
        assertStreakAndTotal(2, 3);
    }

    @Test
    void 그제_일기를_삭제하면_어제부터의_연속만_남는다() {
        // given
        givenWritten(0, 1, 2, 3);
        givenDeleted(2);

        // when
        userProfileUpdater.syncStreak(USER_ID, ZONE);

        // then
        assertStreakAndTotal(2, 3);
    }

    @Test
    void 연속_중간의_과거_일기를_삭제하면_그_이후의_연속만_남는다() {
        // given
        givenWritten(0, 1, 2, 3, 4, 5);
        givenDeleted(4);

        // when
        userProfileUpdater.syncStreak(USER_ID, ZONE);

        // then
        assertStreakAndTotal(4, 5);
    }

    @Test
    void 연속과_무관한_과거_일기를_삭제하면_누적만_감소한다() {
        // given
        givenWritten(0, 1, 10);
        givenDeleted(10);

        // when
        userProfileUpdater.syncStreak(USER_ID, ZONE);

        // then
        assertStreakAndTotal(2, 2);
    }

    @Test
    void 모든_일기를_삭제하면_연속과_누적이_0이_된다() {
        // given
        givenWritten(0);
        givenDeleted(0);

        // when
        userProfileUpdater.syncStreak(USER_ID, ZONE);

        // then
        assertStreakAndTotal(0, 0);
    }

    // ─── 기록 살리기로 재작성 ────────────────────────────────────────────────────

    @Test
    void 삭제한_오늘을_기록_살리기로_다시_쓰면_연속과_누적이_복귀한다() {
        // given
        givenWritten(0, 1, 2);
        givenDeleted(0);
        userProfileUpdater.syncStreak(USER_ID, ZONE);

        // when
        recover(0);

        // then
        assertStreakAndTotal(3, 3);
    }

    @Test
    void 삭제한_어제를_기록_살리기로_다시_쓰면_연속과_누적이_복귀한다() {
        // given
        givenWritten(0, 1, 2, 3);
        givenDeleted(1);
        userProfileUpdater.syncStreak(USER_ID, ZONE);

        // when
        recover(1);

        // then
        assertStreakAndTotal(4, 4);
    }

    @Test
    void 삭제한_과거_일기를_기록_살리기로_다시_쓰면_연속과_누적이_복귀한다() {
        // given
        givenWritten(0, 1, 2, 3, 4, 5);
        givenDeleted(4);
        userProfileUpdater.syncStreak(USER_ID, ZONE);

        // when
        recover(4);

        // then
        assertStreakAndTotal(6, 6);
    }

    @Test
    void 기록_살리기로_다시_쓴_일기는_이후_재계산에도_연속에_포함된다() {
        // given
        givenWritten(0, 1, 2, 3);
        givenDeleted(1);
        recover(1);

        // when
        userProfileUpdater.syncStreak(USER_ID, ZONE);

        // then
        assertStreakAndTotal(4, 4);
    }

    // ─── 헬퍼 ────────────────────────────────────────────────────────────────────

    private void givenWritten(int... daysAgo) {
        for (int d : daysAgo) calendar.put(today.minusDays(d), WriteStatus.WRITTEN);
    }

    private void givenDeleted(int daysAgo) {
        calendar.put(today.minusDays(daysAgo), WriteStatus.DELETED);
    }

    private void recover(int daysAgo) {
        LocalDate date = today.minusDays(daysAgo);
        calendar.put(date, WriteStatus.RECOVERED);
        userProfileUpdater.incrementTotalDiariesAndRecalculateStreak(USER_ID, date, ZONE);
    }

    private void assertStreakAndTotal(int streak, int total) {
        assertThat(profile.getStreak()).isEqualTo(streak);
        assertThat(profile.getTotalDiaries()).isEqualTo(total);
    }
}
