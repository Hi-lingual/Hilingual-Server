package org.sopt.controller.subscription.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.sopt.revenuecat.RevenueCatService;
import org.sopt.revenuecat.dto.res.RevenueCatSubscriberRes;
import org.sopt.subscription.domain.UserSubscription;
import org.sopt.user.domain.User;
import org.sopt.user.facade.UserFacade;
import org.springframework.stereotype.Service;

import java.util.Optional;

// RevenueCat 호출이 트랜잭션 안에 들어가지 않도록 클래스에 @Transactional을 붙이지 않음
@Slf4j
@Service
@RequiredArgsConstructor
public class SubscriptionSyncService {

    private final UserFacade userFacade;
    private final RevenueCatService revenueCatService;
    private final SubscriptionSyncWriter subscriptionSyncWriter;

    // 멤버십 시작(결제·복원 직후), 회원가입 직후에 사용함
    public UserSubscription syncByUserId(final Long userId) {
        User user = userFacade.getUserById(userId);
        return sync(user);
    }

    // 웹훅에서 사용함, 탈퇴 등으로 유저가 없으면 아무것도 하지 않음
    public Optional<UserSubscription> syncByAppUserId(final String appUserId) {
        Optional<User> user = userFacade.findByExternalId(appUserId);
        if (user.isEmpty()) {
            log.info("[Subscription] 동기화 대상 유저 없음 appUserId={}", appUserId);
            return Optional.empty();
        }
        return Optional.of(sync(user.get()));
    }

    private UserSubscription sync(final User user) {
        RevenueCatSubscriberRes response = revenueCatService.getSubscriber(user.getExternalId());
        return subscriptionSyncWriter.save(
                user.getId(),
                SubscriptionSnapshotMapper.toSnapshot(response),
                SubscriptionSnapshotMapper.toUtc(response.requestDate())
        );
    }
}
