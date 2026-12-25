package org.sopt.subscription.dto;

import java.time.LocalDateTime;

// RevenueCat 조회 결과 중 구독 판정에 필요한 값만 담음
// Feign 응답 DTO(external 모듈)를 domain이 직접 참조하지 않도록 중간 객체로 둠
// 시각은 모두 UTC 기준임
public record SubscriptionSnapshot(
        String productId,
        String store,
        LocalDateTime expiresAt,
        LocalDateTime gracePeriodExpiresAt,
        LocalDateTime unsubscribeDetectedAt,
        LocalDateTime billingIssueDetectedAt,
        LocalDateTime refundedAt,
        boolean isSandbox
) {
    // 엔타이틀먼트가 없는 경우(이전, 환불 후 회수 등)에 사용함
    public static SubscriptionSnapshot empty() {
        return new SubscriptionSnapshot(null, null, null, null, null, null, null, false);
    }
}
