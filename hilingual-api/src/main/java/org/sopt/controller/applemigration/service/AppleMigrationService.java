package org.sopt.controller.applemigration.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.sopt.controller.applemigration.util.AppleMigrationClient;
import org.sopt.controller.applemigration.util.AppleProperties;
import org.sopt.controller.applemigration.util.AppleSubWriter;
import org.sopt.user.domain.User;
import org.sopt.user.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.awt.print.Pageable;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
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


    private static final int PAGE_SIZE = 200;

    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "apple-migration");
        t.setDaemon(true);
        return t;
    });

    private volatile Progress current;

    public Map<String, Object> startGenerate() {
        return start("generate", props.teamA(), users::findTransferTargets,
                (token, user) -> writer.saveTransferSub(
                        user.getId(), client.transferSub(token, user.getProviderId())));
    }

    // ---- 전체 배치 (백그라운드). 토큰 발급까지는 동기 → 키/설정 오류는 응답에 바로 노출 ----

    public Map<String, Object> startExchange() {
        return start("exchange", props.teamB(), users::findExchangeTargets,
                (token, user) -> {
                    Map<String, Object> res = client.exchange(token, user.getAppleTransferSub());
                    writer.migrate(user.getId(), Objects.requireNonNull((String) res.get("sub")));
                });
    }

    public Map<String, Object> status() {
        Progress p = current;
        if (p == null) return Map.of("state", "IDLE");
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", p.name);
        m.put("state", p.state);
        m.put("ok", p.ok.get());
        m.put("fail", p.fail.get());
        m.put("processed", p.ok.get() + p.fail.get());
        m.put("lastId", p.lastId);
        m.put("startedAt", p.startedAt);
        m.put("finishedAt", p.finishedAt);
        m.put("error", p.error);
        m.put("failures", p.failures);   // 최대 20개
        return m;
    }

    private synchronized Map<String, Object> start(String name, AppleProperties.Team team,
                                                   BiFunction<Long, Pageable, List<User>> finder,
                                                   BiConsumer<String, User> job) {
        Progress running = current;
        if (running != null && "RUNNING".equals(running.state)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 실행 중: " + running.name);
        }
        String firstToken = client.accessToken(team);     // 실패 시 예외가 그대로 HTTP 응답으로
        Progress p = new Progress(name);
        current = p;
        executor.submit(() -> loop(p, team, finder, job, firstToken));
        return status();
    }

    private void loop(Progress p, AppleProperties.Team team,
                      BiFunction<Long, Pageable, List<User>> finder,
                      BiConsumer<String, User> job, String firstToken) {
        try {
            String token = firstToken;
            Instant issued = Instant.now();
            long lastId = 0;

            while (true) {
                List<User> page = finder.apply(lastId, (Pageable) PageRequest.of(0, PAGE_SIZE));
                if (page.isEmpty()) break;

                for (User user : page) {
                    lastId = user.getId();            // 실패해도 다음으로 (무한루프 방지)
                    p.lastId = lastId;
                    try {
                        if (issued.isBefore(Instant.now().minus(Duration.ofMinutes(50)))) {
                            token = client.accessToken(team);   // 유효시간 1시간
                            issued = Instant.now();
                        }
                        job.accept(token, user);
                        p.ok.incrementAndGet();
                    } catch (Exception e) {
                        p.fail.incrementAndGet();
                        log.warn("[apple-{}] userId={} 실패: {}", p.name, user.getId(), e.getMessage());
                        if (p.failures.size() < 20) {
                            p.failures.add("userId=" + user.getId() + " " + e.getMessage());
                        }
                    }
                    int done = p.ok.get() + p.fail.get();
                    if (done % 100 == 0) {
                        log.info("[apple-{}] 진행 {}건 (ok={}, fail={}, lastId={})",
                                p.name, done, p.ok.get(), p.fail.get(), lastId);
                    }
                }
            }
            p.state = "DONE";
            log.info("[apple-{}] 완료 ok={} fail={}", p.name, p.ok.get(), p.fail.get());
        } catch (Throwable t) {
            p.state = "ERROR";
            p.error = t.toString();
            log.error("[apple-{}] 중단", p.name, t);
        } finally {
            p.finishedAt = Instant.now();
        }
    }

    /** 진행 상황 (status API 로 조회) */
    private static class Progress {
        final String name;
        final Instant startedAt = Instant.now();
        final AtomicInteger ok = new AtomicInteger();
        final AtomicInteger fail = new AtomicInteger();
        final List<String> failures = new CopyOnWriteArrayList<>();
        volatile String state = "RUNNING";            // RUNNING / DONE / ERROR
        volatile long lastId;
        volatile Instant finishedAt;
        volatile String error;
        Progress(String name) { this.name = name; }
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