package org.sopt.subscription.facade;

import lombok.RequiredArgsConstructor;
import org.sopt.subscription.domain.SubscriptionEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class SubscriptionEventFacade {

    private final SubscriptionEventRetriever subscriptionEventRetriever;
    private final SubscriptionEventSaver subscriptionEventSaver;

    // 처음 받은 이벤트는 저장하고, 이미 받은 이벤트는 기존 기록을 반환함
    // 동시에 같은 이벤트가 들어오면 DataIntegrityViolationException이 호출한 쪽으로 전달됨
    @Transactional
    public SubscriptionEvent receive(final SubscriptionEvent event) {
        return subscriptionEventRetriever.findByEventId(event.getEventId())
                .orElseGet(() -> subscriptionEventSaver.save(event));
    }

    @Transactional
    public void markProcessed(final Long id, final LocalDateTime now) {
        subscriptionEventRetriever.findById(id).ifPresent(event -> event.markProcessed(now));
    }

    @Transactional
    public void markFailed(final Long id, final LocalDateTime now) {
        subscriptionEventRetriever.findById(id).ifPresent(event -> event.markFailed(now));
    }

    @Transactional(readOnly = true)
    public Optional<SubscriptionEvent> findByEventId(final String eventId) {
        return subscriptionEventRetriever.findByEventId(eventId);
    }
}
