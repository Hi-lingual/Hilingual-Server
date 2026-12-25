package org.sopt.controller.subscription.api;

import lombok.RequiredArgsConstructor;
import org.sopt.controller.subscription.service.RevenueCatWebhookService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/webhooks")
public class RevenueCatWebhookController {

    private final RevenueCatWebhookService revenueCatWebhookService;

    // RevenueCat 웹훅 수신 API (JWT 인증 대신 Authorization 헤더 값으로 검증함)
    // 원본 저장을 위해 본문을 문자열로 받음
    @PostMapping("/revenuecat")
    public ResponseEntity<Void> receive(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody String payload
    ) {
        revenueCatWebhookService.handle(authorization, payload);
        return ResponseEntity.ok().build();
    }
}
