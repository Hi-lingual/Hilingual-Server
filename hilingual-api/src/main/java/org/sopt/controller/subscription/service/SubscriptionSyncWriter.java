package org.sopt.controller.subscription.service;

import lombok.RequiredArgsConstructor;
import org.sopt.subscription.domain.UserSubscription;
import org.sopt.subscription.dto.SubscriptionSnapshot;
import org.sopt.subscription.facade.SubscriptionFacade;
import org.sopt.user.domain.User;
import org.sopt.user.facade.UserFacade;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

// RevenueCat 호출과 저장의 트랜잭션을 분리하기 위해 별도 빈으로 둠 (같은 클래스 내부 호출은 @Transactional이 적용되지 않음)
@Component
@RequiredArgsConstructor
public class SubscriptionSyncWriter {

    private final UserFacade userFacade;
    private final SubscriptionFacade subscriptionFacade;

    // 멤버십 시작 API와 웹훅이 동시에 와도 순서대로 저장되도록 유저 행을 잠금
    @Transactional
    public UserSubscription save(final Long userId, final SubscriptionSnapshot snapshot, final LocalDateTime syncedAt) {
        User lockedUser = userFacade.getUserByIdWithLock(userId);
        return subscriptionFacade.sync(lockedUser, snapshot, syncedAt);
    }
}
