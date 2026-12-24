package org.sopt.controller.subscription.service;

import lombok.RequiredArgsConstructor;
import org.sopt.controller.subscription.dto.RevenueCatWebhookReq.Event;
import org.sopt.subscription.domain.SubscriptionEvent;
import org.sopt.subscription.facade.SubscriptionEventFacade;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class SubscriptionEventWriter {

    private final SubscriptionEventFacade subscriptionEventFacade;

    // 처리해야 할 이벤트면 기록을 반환하고, 이미 처리했거나 동시에 들어온 중복이면 빈 값을 반환함
    public Optional<SubscriptionEvent> receive(final Event event, final String appUserId, final String payload) {
        SubscriptionEvent received;
        try {
            received = subscriptionEventFacade.receive(SubscriptionEvent.received(
                    event.id(),
                    event.type(),
                    appUserId,
                    event.environment(),
                    toUtc(event.eventTimestampMs()),
                    payload
            ));
        } catch (DataIntegrityViolationException e) {
            // 같은 이벤트가 동시에 들어와 다른 요청이 먼저 저장한 경우임, 그쪽이 실패하면 RevenueCat 재시도로 다시 처리됨
            return Optional.empty();
        }
        return received.isProcessed() ? Optional.empty() : Optional.of(received);
    }

    public void markProcessed(final SubscriptionEvent event) {
        subscriptionEventFacade.markProcessed(event.getId(), LocalDateTime.now(ZoneOffset.UTC));
    }

    public void markFailed(final SubscriptionEvent event) {
        subscriptionEventFacade.markFailed(event.getId(), LocalDateTime.now(ZoneOffset.UTC));
    }

    private LocalDateTime toUtc(final Long epochMillis) {
        return epochMillis == null ? null : LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneOffset.UTC);
    }
}
