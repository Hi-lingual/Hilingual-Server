package org.sopt.controller.wrapup.type;

// P2 유형: 해당 연도 일기 수 기준 (경계값은 기능명세서 고정값)
public enum DiaryType {
    FRESH_START,     // 0 ~ 3
    JUST_VIBING,     // 4 ~ 10
    ON_A_ROLL,       // 11 ~ 50
    LOCKED_IN,       // 51 ~ 99
    BUILT_DIFFERENT; // 100 이상

    public static DiaryType from(final long entries) {
        if (entries <= 3) return FRESH_START;
        if (entries <= 10) return JUST_VIBING;
        if (entries <= 50) return ON_A_ROLL;
        if (entries <= 99) return LOCKED_IN;
        return BUILT_DIFFERENT;
    }
}
