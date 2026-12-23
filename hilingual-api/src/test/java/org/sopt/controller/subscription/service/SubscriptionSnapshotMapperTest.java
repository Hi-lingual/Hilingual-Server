package org.sopt.controller.subscription.service;

import org.junit.jupiter.api.Test;
import org.sopt.revenuecat.RevenueCatConstant;
import org.sopt.revenuecat.dto.res.RevenueCatSubscriberRes;
import org.sopt.revenuecat.dto.res.RevenueCatSubscriberRes.Entitlement;
import org.sopt.revenuecat.dto.res.RevenueCatSubscriberRes.Subscriber;
import org.sopt.revenuecat.dto.res.RevenueCatSubscriberRes.Subscription;
import org.sopt.subscription.dto.SubscriptionSnapshot;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SubscriptionSnapshotMapperTest {

    private static final String PRODUCT_ID = "monthly";
    private static final Instant REQUEST_DATE = Instant.parse("2026-12-24T00:00:00Z");
    private static final Instant EXPIRES = Instant.parse("2027-01-24T00:00:00Z");
    private static final Instant UNSUBSCRIBED = Instant.parse("2026-12-25T00:00:00Z");

    @Test
    void 엔타이틀먼트가_있으면_만료일과_구독_정보를_변환한다() {
        RevenueCatSubscriberRes response = response(
                Map.of(RevenueCatConstant.ENTITLEMENT_ID, new Entitlement(PRODUCT_ID, EXPIRES, null, REQUEST_DATE)),
                Map.of(PRODUCT_ID, new Subscription("app_store", true, EXPIRES, UNSUBSCRIBED, null, null))
        );

        SubscriptionSnapshot snapshot = SubscriptionSnapshotMapper.toSnapshot(response);

        assertThat(snapshot.productId()).isEqualTo(PRODUCT_ID);
        assertThat(snapshot.store()).isEqualTo("app_store");
        assertThat(snapshot.expiresAt()).isEqualTo(LocalDateTime.of(2027, 1, 24, 0, 0));
        assertThat(snapshot.unsubscribeDetectedAt()).isEqualTo(LocalDateTime.of(2026, 12, 25, 0, 0));
        assertThat(snapshot.isSandbox()).isTrue();
    }

    @Test
    void 엔타이틀먼트가_없으면_빈_값을_반환한다() {
        RevenueCatSubscriberRes response = response(Map.of(), Map.of());

        SubscriptionSnapshot snapshot = SubscriptionSnapshotMapper.toSnapshot(response);

        assertThat(snapshot).isEqualTo(SubscriptionSnapshot.empty());
    }

    @Test
    void 상품의_구독_정보가_없어도_만료일은_변환한다() {
        RevenueCatSubscriberRes response = response(
                Map.of(RevenueCatConstant.ENTITLEMENT_ID, new Entitlement(PRODUCT_ID, EXPIRES, null, REQUEST_DATE)),
                null
        );

        SubscriptionSnapshot snapshot = SubscriptionSnapshotMapper.toSnapshot(response);

        assertThat(snapshot.expiresAt()).isEqualTo(LocalDateTime.of(2027, 1, 24, 0, 0));
        assertThat(snapshot.store()).isNull();
        assertThat(snapshot.isSandbox()).isFalse();
    }

    private RevenueCatSubscriberRes response(final Map<String, Entitlement> entitlements,
                                             final Map<String, Subscription> subscriptions) {
        return new RevenueCatSubscriberRes(REQUEST_DATE, new Subscriber(entitlements, subscriptions));
    }
}
