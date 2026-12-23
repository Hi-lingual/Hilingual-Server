package org.sopt.subscription.facade;

import lombok.RequiredArgsConstructor;
import org.sopt.subscription.domain.UserSubscription;
import org.sopt.subscription.repository.UserSubscriptionRepository;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class UserSubscriptionSaver {

    private final UserSubscriptionRepository userSubscriptionRepository;

    public UserSubscription save(final UserSubscription userSubscription) {
        return userSubscriptionRepository.save(userSubscription);
    }
}
