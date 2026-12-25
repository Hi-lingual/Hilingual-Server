package org.sopt.controller.subscription.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.sopt.revenuecat.RevenueCatService;
import org.sopt.revenuecat.dto.res.RevenueCatSubscriberRes;
import org.sopt.revenuecat.dto.res.RevenueCatSubscriberRes.Subscriber;
import org.sopt.subscription.dto.SubscriptionSnapshot;
import org.sopt.user.domain.User;
import org.sopt.user.facade.UserFacade;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SubscriptionSyncServiceTest {

    @Mock
    private UserFacade userFacade;

    @Mock
    private RevenueCatService revenueCatService;

    @Mock
    private SubscriptionSyncWriter subscriptionSyncWriter;

    @InjectMocks
    private SubscriptionSyncService subscriptionSyncService;

    private static final Long USER_ID = 1L;
    private static final String EXTERNAL_ID = "external-id";
    private static final Instant REQUEST_DATE = Instant.parse("2026-12-24T00:00:00Z");

    @Test
    void 유저의_external_id로_조회하고_응답_시각과_함께_저장한다() {
        User user = user();
        when(userFacade.getUserById(USER_ID)).thenReturn(user);
        when(revenueCatService.getSubscriber(EXTERNAL_ID))
                .thenReturn(new RevenueCatSubscriberRes(REQUEST_DATE, new Subscriber(Map.of(), Map.of())));

        subscriptionSyncService.syncByUserId(USER_ID);

        verify(subscriptionSyncWriter).save(
                USER_ID,
                SubscriptionSnapshot.empty(),
                LocalDateTime.of(2026, 12, 24, 0, 0)
        );
    }

    @Test
    void 웹훅_대상_유저가_없으면_RevenueCat을_호출하지_않는다() {
        when(userFacade.findByExternalId(EXTERNAL_ID)).thenReturn(Optional.empty());

        Optional<?> result = subscriptionSyncService.syncByAppUserId(EXTERNAL_ID);

        assertThat(result).isEmpty();
        verify(revenueCatService, never()).getSubscriber(anyString());
        verifyNoInteractions(subscriptionSyncWriter);
    }

    private User user() {
        User user = User.ref(USER_ID);
        ReflectionTestUtils.setField(user, "externalId", EXTERNAL_ID);
        return user;
    }
}
