package org.sopt.controller.applemigration.api;

import lombok.RequiredArgsConstructor;
import org.sopt.controller.applemigration.service.AppleMigrationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

// TODO 이전 완료 후 삭제
@RestController
@RequestMapping("/admin/apple-migration")
@RequiredArgsConstructor
public class AppleMigrationController {

    private final AppleMigrationService service;

    // 전체 배치 (비동기)
    @PostMapping("/generate")
    @PreAuthorize("hasRole('ADMIN')")
    public void generate() {
        CompletableFuture.runAsync(service::generateTransferSubs);
    }

    @PostMapping("/exchange")
    public void exchange() {
        CompletableFuture.runAsync(service::exchangeTransferSubs);
    }

    // 1명 테스트 (동기 처리)
    @PostMapping("/generate/{userId}")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> generateOne(
            @PathVariable Long userId
    ) {
        service.generateOne(userId);
        return Map.of("userId", userId, "status", "ok");
    }

    @PostMapping("/exchange/{userId}")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> exchangeOne(
            @PathVariable Long userId
    ) {
        service.exchangeOne(userId);
        return Map.of("userId", userId, "status", "ok");
    }
}
