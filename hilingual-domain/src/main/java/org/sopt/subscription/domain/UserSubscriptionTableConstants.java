package org.sopt.subscription.domain;

public class UserSubscriptionTableConstants {
    public static final String TABLE_USER_SUBSCRIPTION = "user_subscription";
    public static final String UK_USER_SUBSCRIPTION_USER = "uk_user_subscription_user";

    public static final String COLUMN_ID = "id";
    public static final String COLUMN_USER_ID = "user_id";
    public static final String COLUMN_PRODUCT_ID = "product_id";
    public static final String COLUMN_STORE = "store"; // RevenueCat store 값을 그대로 저장함 (app_store, play_store, test_store 등)
    public static final String COLUMN_EXPIRES_AT = "expires_at";
    public static final String COLUMN_GRACE_PERIOD_EXPIRES_AT = "grace_period_expires_at";
    public static final String COLUMN_UNSUBSCRIBE_DETECTED_AT = "unsubscribe_detected_at";
    public static final String COLUMN_BILLING_ISSUE_DETECTED_AT = "billing_issue_detected_at";
    public static final String COLUMN_REFUNDED_AT = "refunded_at";
    public static final String COLUMN_IS_SANDBOX = "is_sandbox";
    public static final String COLUMN_LAST_SYNCED_AT = "last_synced_at";

    public static final int PRODUCT_ID_MAX_LENGTH = 100;
    public static final int STORE_MAX_LENGTH = 20;
}
