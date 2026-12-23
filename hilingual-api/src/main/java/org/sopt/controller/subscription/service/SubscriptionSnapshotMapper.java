package org.sopt.controller.subscription.service;

import org.sopt.revenuecat.RevenueCatConstant;
import org.sopt.revenuecat.dto.res.RevenueCatSubscriberRes;
import org.sopt.revenuecat.dto.res.RevenueCatSubscriberRes.Entitlement;
import org.sopt.revenuecat.dto.res.RevenueCatSubscriberRes.Subscriber;
import org.sopt.revenuecat.dto.res.RevenueCatSubscriberRes.Subscription;
import org.sopt.subscription.dto.SubscriptionSnapshot;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;

public final class SubscriptionSnapshotMapper {

    private SubscriptionSnapshotMapper() {
    }

    // 엔타이틀먼트가 없으면(구독 이력 없음, 다른 계정으로 이전됨 등) 빈 값으로 덮어써 비구독 상태로 만듦
    public static SubscriptionSnapshot toSnapshot(final RevenueCatSubscriberRes response) {
        Subscriber subscriber = response.subscriber();
        Entitlement entitlement = get(subscriber.entitlements(), RevenueCatConstant.ENTITLEMENT_ID);
        if (entitlement == null) {
            return SubscriptionSnapshot.empty();
        }

        // 엔타이틀먼트를 열어준 상품의 구독 정보에서 스토어, 해지 예약, 결제 실패, 환불 값을 가져옴
        Subscription subscription = get(subscriber.subscriptions(), entitlement.productIdentifier());

        return new SubscriptionSnapshot(
                entitlement.productIdentifier(),
                subscription == null ? null : subscription.store(),
                toUtc(entitlement.expiresDate()),
                toUtc(entitlement.gracePeriodExpiresDate()),
                subscription == null ? null : toUtc(subscription.unsubscribeDetectedAt()),
                subscription == null ? null : toUtc(subscription.billingIssuesDetectedAt()),
                subscription == null ? null : toUtc(subscription.refundedAt()),
                subscription != null && Boolean.TRUE.equals(subscription.isSandbox())
        );
    }

    public static LocalDateTime toUtc(final Instant instant) {
        return instant == null ? null : LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static <T> T get(final Map<String, T> map, final String key) {
        if (map == null || key == null) {
            return null;
        }
        return map.get(key);
    }
}
