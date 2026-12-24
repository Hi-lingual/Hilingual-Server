package org.sopt.subscription.facade;

import lombok.RequiredArgsConstructor;
import org.sopt.subscription.domain.SubscriptionEvent;
import org.sopt.subscription.repository.SubscriptionEventRepository;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SubscriptionEventSaver {

    private final SubscriptionEventRepository subscriptionEventRepository;

    // 같은 이벤트가 동시에 들어오면 유니크 제약 위반이 바로 드러나도록 즉시 flush함
    public SubscriptionEvent save(final SubscriptionEvent subscriptionEvent) {
        return subscriptionEventRepository.saveAndFlush(subscriptionEvent);
    }
}
