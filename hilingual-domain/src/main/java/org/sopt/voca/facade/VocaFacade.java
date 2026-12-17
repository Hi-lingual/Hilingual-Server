package org.sopt.voca.facade;

import lombok.RequiredArgsConstructor;
import org.sopt.voca.domain.Voca;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class VocaFacade {

    private final VocaRetriever vocaRetriever;
    private final VocaRemover vocaRemover;
    private final VocaUpdater vocaUpdater;

    public boolean existsByUserIdAndRecommendId(final Long userId, final Long recommendId) {
        return vocaRetriever.existsByUserIdAndRecommendId(userId, recommendId);
    }

    public Optional<Voca> findOptionalByUserIdAndRecommendId(final Long userId, final Long recommendId) {
        return vocaRetriever.findOptionalByUserIdAndRecommendId(userId, recommendId);
    }

    public void updateMemorization(final Long userId, final Map<Long, Boolean> memorizationByRecommendId){
        vocaUpdater.updateMemorization(userId, memorizationByRecommendId);
    }

    public void deleteAllByUserId(final long userId) {
        vocaRemover.deleteAllByUserId(userId);
    }

    // 기간 내 저장했고 지금도 단어장에 남아 있는 표현 수 (start, end는 UTC 기준, [start, end))
    public long countSavedBetween(final Long userId, final LocalDateTime start, final LocalDateTime end) {
        return vocaRetriever.countSavedBetween(userId, start, end);
    }
}
