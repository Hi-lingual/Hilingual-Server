package org.sopt.controller.subscription.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.sopt.controller.subscription.exception.InvalidWebhookAuthorizationException;
import org.sopt.controller.subscription.exception.InvalidWebhookPayloadException;
import org.sopt.revenuecat.RevenueCatProperties;
import org.sopt.revenuecat.exception.RevenueCatApiException;
import org.sopt.revenuecat.exception.RevenueCatErrorCode;
import org.sopt.subscription.domain.SubscriptionEvent;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RevenueCatWebhookServiceTest {

    private static final String AUTHORIZATION = "Bearer webhook-secret";

    @Mock
    private SubscriptionEventWriter subscriptionEventWriter;

    @Mock
    private SubscriptionSyncService subscriptionSyncService;

    private RevenueCatWebhookService revenueCatWebhookService;

    @BeforeEach
    void setUp() {
        RevenueCatProperties properties = new RevenueCatProperties();
        properties.setWebhookAuthorization(AUTHORIZATION);
        revenueCatWebhookService = new RevenueCatWebhookService(
                properties, new ObjectMapper(), subscriptionEventWriter, subscriptionSyncService);
    }

    @Test
    void 인증_헤더가_다르면_이벤트를_기록하지_않고_거부한다() {
        assertThatThrownBy(() -> revenueCatWebhookService.handle("Bearer wrong", renewal("evt-1")))
                .isInstanceOf(InvalidWebhookAuthorizationException.class);

        verifyNoInteractions(subscriptionEventWriter, subscriptionSyncService);
    }

    @Test
    void 본문이_올바르지_않으면_거부한다() {
        assertThatThrownBy(() -> revenueCatWebhookService.handle(AUTHORIZATION, "{\"event\":{}}"))
                .isInstanceOf(InvalidWebhookPayloadException.class);

        verifyNoInteractions(subscriptionEventWriter, subscriptionSyncService);
    }

    @Test
    void 이미_처리한_이벤트면_동기화하지_않는다() {
        when(subscriptionEventWriter.receive(any(), any(), anyString())).thenReturn(Optional.empty());

        revenueCatWebhookService.handle(AUTHORIZATION, renewal("evt-1"));

        verifyNoInteractions(subscriptionSyncService);
    }

    @Test
    void 일반_이벤트는_익명_ID를_제외한_유저를_동기화하고_처리_완료로_표시한다() {
        SubscriptionEvent event = mock(SubscriptionEvent.class);
        when(subscriptionEventWriter.receive(any(), eq("user-a"), anyString())).thenReturn(Optional.of(event));

        revenueCatWebhookService.handle(AUTHORIZATION, renewal("evt-1"));

        verify(subscriptionSyncService).syncByAppUserId("user-a");
        verify(subscriptionSyncService, never()).syncByAppUserId("$RCAnonymousID:abc");
        verify(subscriptionEventWriter).markProcessed(event);
    }

    @Test
    void TRANSFER는_구독을_받은_유저와_잃은_유저를_모두_동기화한다() {
        SubscriptionEvent event = mock(SubscriptionEvent.class);
        when(subscriptionEventWriter.receive(any(), any(), anyString())).thenReturn(Optional.of(event));

        revenueCatWebhookService.handle(AUTHORIZATION, """
                {"api_version":"1.0","event":{"id":"evt-2","type":"TRANSFER",
                 "transferred_from":["user-old"],"transferred_to":["user-new"]}}
                """);

        verify(subscriptionSyncService).syncByAppUserId("user-new");
        verify(subscriptionSyncService).syncByAppUserId("user-old");
        verify(subscriptionEventWriter).markProcessed(event);
    }

    @Test
    void 동기화에_실패하면_실패로_표시하고_예외를_다시_던진다() {
        SubscriptionEvent event = mock(SubscriptionEvent.class);
        when(subscriptionEventWriter.receive(any(), any(), anyString())).thenReturn(Optional.of(event));
        when(subscriptionSyncService.syncByAppUserId("user-a"))
                .thenThrow(new RevenueCatApiException(RevenueCatErrorCode.REVENUECAT_API_ERROR));

        assertThatThrownBy(() -> revenueCatWebhookService.handle(AUTHORIZATION, renewal("evt-1")))
                .isInstanceOf(RevenueCatApiException.class);

        verify(subscriptionEventWriter).markFailed(event);
        verify(subscriptionEventWriter, never()).markProcessed(any());
    }

    private String renewal(final String eventId) {
        return """
                {"api_version":"1.0","event":{"id":"%s","type":"RENEWAL","app_user_id":"user-a",
                 "original_app_user_id":"$RCAnonymousID:abc","aliases":["user-a","$RCAnonymousID:abc"],
                 "environment":"SANDBOX","event_timestamp_ms":1766534400000,"unknown_field":"무시됨"}}
                """.formatted(eventId);
    }
}
