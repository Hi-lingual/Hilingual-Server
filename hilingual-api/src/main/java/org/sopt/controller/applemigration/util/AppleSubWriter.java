package org.sopt.controller.applemigration.util;

import lombok.RequiredArgsConstructor;
import org.sopt.user.domain.User;
import org.sopt.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 유저 1명당 트랜잭션 1개. 더티 체킹이라 BaseTimeEntity 수정 시각도 반영됨
@Service
@RequiredArgsConstructor
public class AppleSubWriter {

    private final UserRepository users;

    @Transactional
    public void saveTransferSub(Long userId, String transferSub) {
        users.findById(userId).orElseThrow().assignAppleTransferSub(transferSub);
    }

    @Transactional
    public void migrate(Long userId, String newSub) {
        User user = users.findById(userId).orElseThrow();
        if (user.getAppleMigratedAt() != null) return;
        if (users.existsByProviderAndProviderId("APPLE", newSub)) {
            // 새 sub 로 이미 가입된 계정이 있음 → 자동 병합하지 말고 수동 확인
            throw new IllegalStateException("새 sub 중복 계정 존재: userId=" + userId);
        }
        user.migrateAppleSub(newSub);
    }
}