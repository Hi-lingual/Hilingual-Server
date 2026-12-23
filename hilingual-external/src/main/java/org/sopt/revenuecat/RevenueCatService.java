package org.sopt.revenuecat;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.sopt.revenuecat.client.RevenueCatClient;
import org.sopt.revenuecat.dto.res.RevenueCatSubscriberRes;
import org.sopt.revenuecat.exception.RevenueCatApiException;
import org.sopt.revenuecat.exception.RevenueCatErrorCode;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class RevenueCatService {

    private final RevenueCatClient revenueCatClient;

    // 트랜잭션 밖에서 호출해야 함 (외부 API 대기 중 DB 연결을 붙잡지 않도록)
    public RevenueCatSubscriberRes getSubscriber(final String appUserId) {
        RevenueCatSubscriberRes response;
        try {
            response = revenueCatClient.getSubscriber(appUserId);
        } catch (FeignException e) {
            log.warn("[RevenueCat] 구독 조회 실패 status={}, appUserId={}", e.status(), appUserId);
            throw new RevenueCatApiException(RevenueCatErrorCode.REVENUECAT_API_ERROR);
        }

        if (response == null || response.subscriber() == null || response.requestDate() == null) {
            log.warn("[RevenueCat] 구독 조회 응답 비어있음 appUserId={}", appUserId);
            throw new RevenueCatApiException(RevenueCatErrorCode.REVENUECAT_INVALID_RESPONSE);
        }
        return response;
    }
}
