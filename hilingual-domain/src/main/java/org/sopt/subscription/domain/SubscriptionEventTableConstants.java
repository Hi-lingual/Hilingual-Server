package org.sopt.subscription.domain;

public class SubscriptionEventTableConstants {
    public static final String TABLE_SUBSCRIPTION_EVENT = "subscription_event";
    public static final String UK_SUBSCRIPTION_EVENT_EVENT_ID = "uk_subscription_event_event_id";

    public static final String COLUMN_ID = "id";
    public static final String COLUMN_EVENT_ID = "event_id";
    public static final String COLUMN_EVENT_TYPE = "event_type";
    public static final String COLUMN_APP_USER_ID = "app_user_id"; // TRANSFER 이벤트는 app_user_id 대신 transferred_to로 오므로 null 허용함
    public static final String COLUMN_ENVIRONMENT = "environment"; // TRANSFER 이벤트는 environment가 없을 수 있어 null 허용함
    public static final String COLUMN_EVENT_AT = "event_at";
    public static final String COLUMN_PAYLOAD = "payload";
    public static final String COLUMN_STATUS = "status";
    public static final String COLUMN_PROCESSED_AT = "processed_at";

    public static final int EVENT_ID_MAX_LENGTH = 100;
    public static final int EVENT_TYPE_MAX_LENGTH = 50;
    public static final int APP_USER_ID_MAX_LENGTH = 100;
    public static final int ENVIRONMENT_MAX_LENGTH = 20;
    public static final int STATUS_MAX_LENGTH = 20;
}
