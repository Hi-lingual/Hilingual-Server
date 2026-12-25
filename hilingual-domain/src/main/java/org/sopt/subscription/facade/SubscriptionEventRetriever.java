package org.sopt.subscription.facade;

import lombok.RequiredArgsConstructor;
import org.sopt.subscription.domain.SubscriptionEvent;
import org.sopt.subscription.repository.SubscriptionEventRepository;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class SubscriptionEventRetriever {

    private final SubscriptionEventRepository subscriptionEventRepository;

    public Optional<SubscriptionEvent> findByEventId(final String eventId) {
        return subscriptionEventRepository.findByEventId(eventId);
    }

    public Optional<SubscriptionEvent> findById(final Long id) {
        return subscriptionEventRepository.findById(id);
    }
}
