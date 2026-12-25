package org.sopt.controller.subscription.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.sopt.controller.subscription.dto.RevenueCatWebhookReq;
import org.sopt.controller.subscription.dto.RevenueCatWebhookReq.Event;
import org.sopt.controller.subscription.exception.InvalidWebhookAuthorizationException;
import org.sopt.controller.subscription.exception.InvalidWebhookPayloadException;
import org.sopt.controller.subscription.exception.SubscriptionApiErrorCode;
import org.sopt.revenuecat.RevenueCatProperties;
import org.sopt.subscription.domain.SubscriptionEvent;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

// 웹훅 처리 실패 시 5xx로 응답해 RevenueCat이 같은 이벤트를 재전송하도록 함
// RevenueCat 호출이 트랜잭션 안에 들어가지 않도록 클래스에 @Transactional을 붙이지 않음
@Slf4j
@Service
@RequiredArgsConstructor
public class RevenueCatWebhookService {

    private static final String TRANSFER = "TRANSFER";
    private static final String ANONYMOUS_ID_PREFIX = "$RCAnonymousID:";

    private final RevenueCatProperties revenueCatProperties;
    private final ObjectMapper objectMapper;
    private final SubscriptionEventWriter subscriptionEventWriter;
    private final SubscriptionSyncService subscriptionSyncService;

    public void handle(final String authorization, final String payload) {
        verifyAuthorization(authorization);
        Event event = parse(payload);
        Set<String> targetIds = targetAppUserIds(event);

        Optional<SubscriptionEvent> received = subscriptionEventWriter.receive(
                event, targetIds.stream().findFirst().orElse(null), payload);
        if (received.isEmpty()) {
            log.info("[RevenueCat Webhook] 이미 처리한 이벤트 eventId={}", event.id());
            return;
        }

        try {
            targetIds.forEach(subscriptionSyncService::syncByAppUserId);
            subscriptionEventWriter.markProcessed(received.get());
        } catch (RuntimeException e) {
            log.warn("[RevenueCat Webhook] 처리 실패 eventId={}, type={}", event.id(), event.type(), e);
            subscriptionEventWriter.markFailed(received.get());
            throw e;
        }
    }

    // 설정값이 비어 있으면 모든 요청을 거부함
    private void verifyAuthorization(final String authorization) {
        String expected = revenueCatProperties.getWebhookAuthorization();
        if (!StringUtils.hasText(expected) || authorization == null
                || !MessageDigest.isEqual(
                        expected.getBytes(StandardCharsets.UTF_8),
                        authorization.getBytes(StandardCharsets.UTF_8))) {
            throw new InvalidWebhookAuthorizationException(SubscriptionApiErrorCode.INVALID_WEBHOOK_AUTHORIZATION);
        }
    }

    private Event parse(final String payload) {
        try {
            RevenueCatWebhookReq req = objectMapper.readValue(payload, RevenueCatWebhookReq.class);
            if (req.event() == null || !StringUtils.hasText(req.event().id()) || !StringUtils.hasText(req.event().type())) {
                throw new InvalidWebhookPayloadException(SubscriptionApiErrorCode.INVALID_WEBHOOK_PAYLOAD);
            }
            return req.event();
        } catch (JsonProcessingException e) {
            throw new InvalidWebhookPayloadException(SubscriptionApiErrorCode.INVALID_WEBHOOK_PAYLOAD);
        }
    }

    // TRANSFER는 구독을 잃은 쪽과 받은 쪽을 모두 다시 맞춤 (웹훅은 받은 쪽 기준으로 한 번만 옴)
    // 그 외 이벤트는 문서 권장대로 app_user_id, original_app_user_id, aliases를 모두 후보로 봄
    private Set<String> targetAppUserIds(final Event event) {
        Set<String> ids = new LinkedHashSet<>();
        if (TRANSFER.equals(event.type())) {
            addAll(ids, event.transferredTo());
            addAll(ids, event.transferredFrom());
        } else {
            add(ids, event.appUserId());
            add(ids, event.originalAppUserId());
            addAll(ids, event.aliases());
        }
        return ids;
    }

    private void addAll(final Set<String> ids, final List<String> values) {
        if (values != null) {
            values.forEach(value -> add(ids, value));
        }
    }

    // 앱에서 logIn 호출 전에 RevenueCat SDK가 자동 발급하는 임시 ID($RCAnonymousID:...)는 우리 유저와 매칭되지 않으므로 제외함
    private void add(final Set<String> ids, final String value) {
        if (StringUtils.hasText(value) && !value.startsWith(ANONYMOUS_ID_PREFIX)) {
            ids.add(value);
        }
    }
}
