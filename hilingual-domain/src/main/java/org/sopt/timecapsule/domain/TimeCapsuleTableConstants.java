package org.sopt.timecapsule.domain;

public class TimeCapsuleTableConstants {
    public static final String TABLE_TIME_CAPSULE = "time_capsule";
    public static final String UK_TIME_CAPSULE_USER_YEAR = "uk_time_capsule_user_year";

    public static final String COLUMN_ID = "id";
    public static final String COLUMN_USER_ID = "user_id";
    public static final String COLUMN_YEAR = "year"; // 몇 년 결산에서 작성했는지 (2026 결산 → 2026)
    public static final String COLUMN_CONTENT = "content";

    public static final int CONTENT_MAX_LENGTH = 300;
}
