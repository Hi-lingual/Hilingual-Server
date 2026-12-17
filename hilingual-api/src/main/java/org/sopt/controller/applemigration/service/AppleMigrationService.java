package org.sopt.controller.applemigration.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.sopt.controller.applemigration.util.AppleMigrationClient;
import org.sopt.controller.applemigration.util.AppleProperties;
import org.sopt.controller.applemigration.util.AppleSubWriter;
import org.sopt.user.domain.User;
import org.sopt.user.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.awt.print.Pageable;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;

@Slf4j
@Service
@RequiredArgsConstructor
public class AppleMigrationService {

    private final AppleMigrationClient client;
    private final AppleProperties props;
    private final UserRepository users;
    private final AppleSubWriter writer;
    private final AtomicBoolean running = new AtomicBoolean();

    // 전체 배치
    public void generateTransferSubs() {
        run("generate", props.teamA(), users::findTransferTargets, (token, user) ->
                writer.saveTransferSub(user.getId(), client.transferSub(token, user.getProviderId())));
    }

    public void exchangeTransferSubs() {
        run("exchange", props.teamB(), users::findExchangeTargets, (token, user) -> {
            Map<String, Object> res = client.exchange(token, user.getAppleTransferSub());
            writer.migrate(user.getId(), Objects.requireNonNull((String) res.get("sub")));
        });
    }

    // 1명 테스트 및 재처리
    public void generateOne(Long userId) {
        User user = users.findById(userId).orElseThrow();
        String token = client.accessToken(props.teamA());
        writer.saveTransferSub(userId, client.transferSub(token, user.getProviderId()));
    }

    public void exchangeOne(Long userId) {
        User user = users.findById(userId).orElseThrow();
        if (user.getAppleTransferSub() == null) {
            throw new IllegalStateException("transfer_sub 없음: userId=" + userId);
        }
        String token = client.accessToken(props.teamB());
        Map<String, Object> res = client.exchange(token, user.getAppleTransferSub());
        writer.migrate(userId, Objects.requireNonNull((String) res.get("sub")));
    }

    private void run(String name, AppleProperties.Team team,
                     BiFunction<Long, Pageable, List<User>> finder,
                     BiConsumer<String, User> job) {
        if (!running.compareAndSet(false, true)) {
            log.warn("[apple-{}] 이미 실행 중", name);
            return;
        }
        try {
            long lastId = 0;
            int ok = 0, fail = 0;
            String token = null;
            Instant issued = Instant.EPOCH;
            List<User> page;
            while (!(page = finder.apply(lastId, (Pageable) PageRequest.of(0, 200))).isEmpty()) {
                for (User user : page) {
                    lastId = user.getId();            // 실패해도 다음으로. 재실행하면 남은 유저만 처리
                    try {
                        if (issued.isBefore(Instant.now().minus(Duration.ofMinutes(50)))) {
                            token = client.accessToken(team);   // 유효시간 1시간
                            issued = Instant.now();
                        }
                        job.accept(token, user);
                        ok++;
                    } catch (Exception e) {
                        fail++;
                        log.warn("[apple-{}] userId={} 실패: {}", name, user.getId(), e.getMessage());
                    }
                }
            }
            log.info("[apple-{}] 완료 ok={} fail={}", name, ok, fail);
        } finally {
            running.set(false);
        }
    }
}