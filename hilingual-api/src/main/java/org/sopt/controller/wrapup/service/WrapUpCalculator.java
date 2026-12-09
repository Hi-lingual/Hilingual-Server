package org.sopt.controller.wrapup.service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * 연말결산 수치 계산. DB나 시간에 의존하지 않는 순수 계산만 둠(단위 테스트 대상).
 */
public final class WrapUpCalculator {

    private static final int SECONDS_OF_DAY = 24 * 60 * 60;
    // 가장 늦게 쓴 일기를 고를 때 하루가 바뀌는 시각 (05:00)
    private static final int DAY_BOUNDARY_SECONDS = 5 * 60 * 60;
    // 작성 시각이 하루에 고르게 퍼져 평균 방향이 정해지지 않는 경우를 가르는 기준
    private static final double EPSILON = 1e-9;

    private WrapUpCalculator() {
    }

    public static long letters(final List<WrapUpDiary> diaries) {
        return diaries.stream().mapToLong(WrapUpDiary::letterCount).sum();
    }

    // 작성일 기준 최장 연속 작성 일수. (user_id, written_date) 유니크라 날짜 중복은 없지만 방어적으로 distinct 처리
    public static int longestStreak(final List<WrapUpDiary> diaries) {
        List<LocalDate> dates = diaries.stream()
                .map(WrapUpDiary::writtenDate)
                .distinct()
                .sorted()
                .toList();

        int longest = 0;
        int current = 0;
        LocalDate prev = null;
        for (LocalDate date : dates) {
            current = (prev != null && prev.plusDays(1).equals(date)) ? current + 1 : 1;
            longest = Math.max(longest, current);
            prev = date;
        }
        return longest;
    }

    /**
     * 저장 시각의 원형 평균 (분 단위 내림).
     * 23:00과 01:00의 평균이 12:00이 아니라 00:00이 되도록 시각을 24시간 원 위의 각도로 바꿔 평균을 냄.
     */
    public static Optional<LocalTime> averageTime(final List<WrapUpDiary> diaries) {
        if (diaries.isEmpty()) return Optional.empty();

        double sumSin = 0;
        double sumCos = 0;
        for (WrapUpDiary diary : diaries) {
            double angle = 2 * Math.PI * diary.savedAt().toLocalTime().toSecondOfDay() / SECONDS_OF_DAY;
            sumSin += Math.sin(angle);
            sumCos += Math.cos(angle);
        }

        int averageSeconds;
        if (Math.hypot(sumSin, sumCos) < EPSILON) {
            // 정확히 반대 시각만 있는 경우(예: 06:00, 18:00) 방향이 없으므로 산술 평균으로 대신함
            averageSeconds = (int) diaries.stream()
                    .mapToInt(d -> d.savedAt().toLocalTime().toSecondOfDay())
                    .average()
                    .orElse(0);
        } else {
            double angle = Math.atan2(sumSin, sumCos);
            if (angle < 0) angle += 2 * Math.PI;
            // 부동소수점 오차(예: 1199.9999)로 1초가 빠지지 않도록 초 단위로 먼저 반올림한 뒤 분 단위로 내림함
            averageSeconds = (int) Math.round(angle / (2 * Math.PI) * SECONDS_OF_DAY) % SECONDS_OF_DAY;
        }

        return Optional.of(LocalTime.ofSecondOfDay(averageSeconds - averageSeconds % 60));
    }

    // 05:00을 하루 경계로 가장 늦은 시각에 저장한 일기. 시각이 같으면 더 최근에 저장한 일기
    public static Optional<WrapUpDiary> latestDiary(final List<WrapUpDiary> diaries) {
        return diaries.stream().max(
                Comparator.comparingInt(WrapUpCalculator::secondsFromDayBoundary)
                        .thenComparing(WrapUpDiary::savedAt)
        );
    }

    // 작성일이 가장 이른 일기
    public static Optional<WrapUpDiary> firstDiary(final List<WrapUpDiary> diaries) {
        return diaries.stream().min(Comparator.comparing(WrapUpDiary::writtenDate));
    }

    // 원문이 가장 긴 일기. 길이가 같으면 작성일이 빠른 일기
    public static Optional<WrapUpDiary> longestDiary(final List<WrapUpDiary> diaries) {
        return diaries.stream().min(
                Comparator.comparingInt(WrapUpDiary::letterCount).reversed()
                        .thenComparing(WrapUpDiary::writtenDate)
        );
    }

    private static int secondsFromDayBoundary(final WrapUpDiary diary) {
        int seconds = diary.savedAt().toLocalTime().toSecondOfDay();
        return Math.floorMod(seconds - DAY_BOUNDARY_SECONDS, SECONDS_OF_DAY);
    }
}
