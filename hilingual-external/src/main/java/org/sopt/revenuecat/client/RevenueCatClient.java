package org.sopt.revenuecat.client;

import org.sopt.revenuecat.RevenueCatConstant;
import org.sopt.revenuecat.dto.res.RevenueCatSubscriberRes;
import org.sopt.revenuecat.feign.RevenueCatFeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(value = "revenueCatClient", url = RevenueCatConstant.REVENUECAT_URL, configuration = RevenueCatFeignConfig.class)
@Component
public interface RevenueCatClient {

    // 없는 app_user_id로 호출하면 RevenueCat에 고객이 새로 생성되므로, 우리 DB에 있는 유저만 조회해야 함
    @GetMapping("/subscribers/{appUserId}")
    RevenueCatSubscriberRes getSubscriber(@PathVariable("appUserId") String appUserId);
}
