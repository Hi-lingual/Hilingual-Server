package org.sopt.subscription.facade;

import lombok.RequiredArgsConstructor;
import org.sopt.subscription.domain.UserSubscription;
import org.sopt.subscription.dto.SubscriptionSnapshot;
import org.sopt.user.domain.User;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class SubscriptionFacade {

    private final UserSubscriptionRetriever userSubscriptionRetriever;
    private final UserSubscriptionSaver userSubscriptionSaver;

    // 구독 정보 화면 등에서 상세 값이 필요할 때 사용함
    @Transactional(readOnly = true)
    public Optional<UserSubscription> findByUserId(final Long userId) {
        return userSubscriptionRetriever.findByUserId(userId);
    }

    // 구독 이력이 없으면 비구독자로 판정함
    @Transactional(readOnly = true)
    public boolean isPremium(final Long userId, final LocalDateTime now) {
        return userSubscriptionRetriever.findByUserId(userId)
                .map(subscription -> subscription.isPremium(now))
                .orElse(false);
    }

    // RevenueCat 조회 결과를 저장함 (없으면 생성, 있으면 덮어씀)
    // 동시 저장 충돌을 막기 위해 호출 전 같은 트랜잭션에서 userFacade.getUserByIdWithLock()으로 유저 행을 잠가야 함
    @Transactional(propagation = Propagation.MANDATORY)
    public UserSubscription sync(final User lockedUser, final SubscriptionSnapshot snapshot, final LocalDateTime syncedAt) {
        return userSubscriptionRetriever.findByUserId(lockedUser.getId())
                .map(subscription -> {
                    subscription.apply(snapshot, syncedAt);
                    return subscription;
                })
                .orElseGet(() -> userSubscriptionSaver.save(UserSubscription.create(lockedUser, snapshot, syncedAt)));
    }
}
