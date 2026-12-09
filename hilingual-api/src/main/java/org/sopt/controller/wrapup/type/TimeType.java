package org.sopt.controller.wrapup.type;

import java.time.LocalTime;

// P4 유형: 평균 작성 시각(현지 시각) 기준
public enum TimeType {
    EARLY_BIRD,  // 05:00 ~ 10:59
    DAYDREAMER,  // 11:00 ~ 17:59
    GOLDEN_HOUR, // 18:00 ~ 21:59
    NIGHT_OWL;   // 22:00 ~ 04:59

    public static TimeType from(final LocalTime time) {
        int hour = time.getHour();
        if (hour >= 5 && hour < 11) return EARLY_BIRD;
        if (hour >= 11 && hour < 18) return DAYDREAMER;
        if (hour >= 18 && hour < 22) return GOLDEN_HOUR;
        return NIGHT_OWL;
    }
}
