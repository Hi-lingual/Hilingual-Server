package org.sopt.subscription.repository;

import org.sopt.subscription.domain.SubscriptionEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubscriptionEventRepository extends JpaRepository<SubscriptionEvent, Long> {

    boolean existsByEventId(String eventId);
}
