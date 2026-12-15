package org.sopt.controller.wrapup.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class WrapUpCalculatorTest {

    private long idSeq = 1L;

    private WrapUpDiary diary(String writtenDate, String text, String savedAt) {
        return new WrapUpDiary(idSeq++, LocalDate.parse(writtenDate), text, null, LocalDateTime.parse(savedAt));
    }

    private WrapUpDiary savedAt(String time) {
        return diary("2026-03-01", "text", "2026-03-01T" + time);
    }

    // ─── 글자 수 ───────────────────────────────────────────────────────────────

    @Test
    void 글자_수는_모든_일기의_원문_글자_수를_더한다() {
        List<WrapUpDiary> diaries = List.of(
                diary("2026-01-01", "abc", "2026-01-01T10:00:00"),
                diary("2026-01-02", "hello", "2026-01-02T10:00:00")
        );

        assertThat(WrapUpCalculator.letters(diaries)).isEqualTo(8);
    }

    // ─── 최장 연속 작성 ─────────────────────────────────────────────────────────

    @Test
    void 최장_연속_작성_일수를_구한다() {
        List<WrapUpDiary> diaries = List.of(
                diary("2026-01-01", "a", "2026-01-01T10:00:00"),
                diary("2026-01-02", "a", "2026-01-02T10:00:00"),
                diary("2026-01-05", "a", "2026-01-05T10:00:00"),
                diary("2026-01-06", "a", "2026-01-06T10:00:00"),
                diary("2026-01-07", "a", "2026-01-07T10:00:00")
        );

        assertThat(WrapUpCalculator.longestStreak(diaries)).isEqualTo(3);
    }

    @Test
    void 월말에서_월초로_이어져도_연속으로_센다() {
        List<WrapUpDiary> diaries = List.of(
                diary("2026-02-28", "a", "2026-02-28T10:00:00"),
                diary("2026-03-01", "a", "2026-03-01T10:00:00")
        );

        assertThat(WrapUpCalculator.longestStreak(diaries)).isEqualTo(2);
    }

    @Test
    void 일기가_없으면_최장_연속_작성은_0이다() {
        assertThat(WrapUpCalculator.longestStreak(List.of())).isZero();
    }

    // ─── 평균 작성 시각 ─────────────────────────────────────────────────────────

    @Test
    void 자정을_넘는_시각은_원형_평균으로_계산한다() {
        List<WrapUpDiary> diaries = List.of(savedAt("23:00:00"), savedAt("01:00:00"));

        assertThat(WrapUpCalculator.averageTime(diaries)).contains(LocalTime.of(0, 0));
    }

    @Test
    void 평균_시각은_분_단위로_내림한다() {
        List<WrapUpDiary> diaries = List.of(savedAt("10:59:40"));

        assertThat(WrapUpCalculator.averageTime(diaries)).contains(LocalTime.of(10, 59));
    }

    @ParameterizedTest
    @ValueSource(strings = {"00:05:00", "00:59:00", "10:59:00", "17:59:00", "21:59:00"})
    void 정각_초에_저장한_시각은_부동소수점_오차로_1분_밀리지_않는다(String time) {
        List<WrapUpDiary> diaries = List.of(savedAt(time));

        assertThat(WrapUpCalculator.averageTime(diaries)).contains(LocalTime.parse(time));
    }

    @Test
    void 하루_모든_분에서_평균_시각이_저장_시각과_같다() {
        for (int minute = 0; minute < 24 * 60; minute++) {
            LocalTime time = LocalTime.of(minute / 60, minute % 60);
            List<WrapUpDiary> diaries = List.of(savedAt(time.toString() + ":00"));

            assertThat(WrapUpCalculator.averageTime(diaries)).as(time.toString()).contains(time);
        }
    }

    @Test
    void 같은_쪽에_모인_시각은_일반_평균과_같다() {
        List<WrapUpDiary> diaries = List.of(savedAt("21:00:00"), savedAt("23:00:00"));

        assertThat(WrapUpCalculator.averageTime(diaries)).contains(LocalTime.of(22, 0));
    }

    @Test
    void 정반대_시각만_있으면_산술_평균으로_대신한다() {
        List<WrapUpDiary> diaries = List.of(savedAt("06:00:00"), savedAt("18:00:00"));

        assertThat(WrapUpCalculator.averageTime(diaries)).contains(LocalTime.of(12, 0));
    }

    @Test
    void 일기가_없으면_평균_시각이_없다() {
        assertThat(WrapUpCalculator.averageTime(List.of())).isEmpty();
    }

    // ─── 가장 늦게 쓴 일기 ──────────────────────────────────────────────────────

    @Test
    void 가장_늦게_쓴_일기는_05시를_하루_경계로_본다() {
        WrapUpDiary at0459 = savedAt("04:59:00");
        WrapUpDiary at2330 = savedAt("23:30:00");
        WrapUpDiary at0500 = savedAt("05:00:00");

        assertThat(WrapUpCalculator.latestDiary(List.of(at2330, at0500, at0459))).contains(at0459);
    }

    @Test
    void 저장_시각이_같으면_더_최근에_저장한_일기를_고른다() {
        WrapUpDiary older = diary("2026-03-01", "a", "2026-03-01T23:00:00");
        WrapUpDiary newer = diary("2026-05-01", "a", "2026-05-01T23:00:00");

        assertThat(WrapUpCalculator.latestDiary(List.of(newer, older))).contains(newer);
    }

    // ─── 첫 일기 / 가장 긴 일기 ─────────────────────────────────────────────────

    @Test
    void 첫_일기는_작성일이_가장_이른_일기다() {
        WrapUpDiary march = diary("2026-03-01", "a", "2026-03-01T10:00:00");
        // 기록 살리기로 나중에 저장했어도 작성일이 빠르면 첫 일기임
        WrapUpDiary january = diary("2026-01-10", "a", "2026-04-01T10:00:00");

        assertThat(WrapUpCalculator.firstDiary(List.of(march, january))).contains(january);
    }

    @Test
    void 가장_긴_일기는_원문이_가장_긴_일기이고_같으면_작성일이_빠른_일기다() {
        WrapUpDiary shortOne = diary("2026-01-01", "aa", "2026-01-01T10:00:00");
        WrapUpDiary longLate = diary("2026-06-01", "aaaa", "2026-06-01T10:00:00");
        WrapUpDiary longEarly = diary("2026-02-01", "bbbb", "2026-02-01T10:00:00");

        assertThat(WrapUpCalculator.longestDiary(List.of(shortOne, longLate, longEarly))).contains(longEarly);
    }
}
