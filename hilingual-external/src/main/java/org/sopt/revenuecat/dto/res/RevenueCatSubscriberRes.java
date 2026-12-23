package org.sopt.revenuecat.dto.res;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.Map;

// 전역 설정이 fail-on-unknown-properties: true라서, 필요한 필드만 받고 나머지는 무시함
@JsonIgnoreProperties(ignoreUnknown = true)
public record RevenueCatSubscriberRes(
        @JsonProperty("request_date") Instant requestDate,
        @JsonProperty("subscriber") Subscriber subscriber
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Subscriber(
            @JsonProperty("entitlements") Map<String, Entitlement> entitlements, // 만료된 엔타이틀먼트도 포함됨
            @JsonProperty("subscriptions") Map<String, Subscription> subscriptions // 키는 상품 ID임
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Entitlement(
            @JsonProperty("product_identifier") String productIdentifier,
            @JsonProperty("expires_date") Instant expiresDate,
            @JsonProperty("grace_period_expires_date") Instant gracePeriodExpiresDate,
            @JsonProperty("purchase_date") Instant purchaseDate
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Subscription(
            @JsonProperty("store") String store,
            @JsonProperty("is_sandbox") Boolean isSandbox,
            @JsonProperty("expires_date") Instant expiresDate,
            @JsonProperty("unsubscribe_detected_at") Instant unsubscribeDetectedAt,
            @JsonProperty("billing_issues_detected_at") Instant billingIssuesDetectedAt,
            @JsonProperty("refunded_at") Instant refundedAt
    ) {
    }
}
