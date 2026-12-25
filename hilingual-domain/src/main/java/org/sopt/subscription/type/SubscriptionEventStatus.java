package org.sopt.subscription.type;

public enum SubscriptionEventStatus {
    RECEIVED,   // 저장만 하고 아직 처리 전임
    PROCESSED,  // RevenueCat 재조회 후 구독 상태 반영 완료함
    FAILED      // 재조회 또는 반영 중 실패함
}
