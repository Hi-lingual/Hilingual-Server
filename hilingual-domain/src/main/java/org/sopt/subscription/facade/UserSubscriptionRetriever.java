package org.sopt.subscription.facade;

import lombok.RequiredArgsConstructor;
import org.sopt.subscription.domain.UserSubscription;
import org.sopt.subscription.repository.UserSubscriptionRepository;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class UserSubscriptionRetriever {

    private final UserSubscriptionRepository userSubscriptionRepository;

    public Optional<UserSubscription> findByUserId(final Long userId) {
        return userSubscriptionRepository.findByUserId(userId);
    }
}
