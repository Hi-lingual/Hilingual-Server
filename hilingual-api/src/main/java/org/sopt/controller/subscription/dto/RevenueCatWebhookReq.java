package org.sopt.controller.subscription.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

// 이벤트 종류마다 필드가 다르고 계속 추가되므로, 필요한 필드만 받고 나머지는 무시함
@JsonIgnoreProperties(ignoreUnknown = true)
public record RevenueCatWebhookReq(
        @JsonProperty("api_version") String apiVersion,
        @JsonProperty("event") Event event
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Event(
            @JsonProperty("id") String id,
            @JsonProperty("type") String type,
            @JsonProperty("app_user_id") String appUserId,
            @JsonProperty("original_app_user_id") String originalAppUserId,
            @JsonProperty("aliases") List<String> aliases,
            @JsonProperty("transferred_from") List<String> transferredFrom,
            @JsonProperty("transferred_to") List<String> transferredTo,
            @JsonProperty("environment") String environment,
            @JsonProperty("event_timestamp_ms") Long eventTimestampMs
    ) {
    }
}
