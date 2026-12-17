package org.sopt.timecapsule.facade;

import lombok.RequiredArgsConstructor;
import org.sopt.timecapsule.domain.TimeCapsule;
import org.sopt.timecapsule.repository.TimeCapsuleRepository;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class TimeCapsuleRetriever {

    private final TimeCapsuleRepository timeCapsuleRepository;

    public boolean exists(final Long userId, final int year) {
        return timeCapsuleRepository.existsByUserIdAndYear(userId, year);
    }

    public Optional<TimeCapsule> find(final Long userId, final int year) {
        return timeCapsuleRepository.findByUserIdAndYear(userId, year);
    }
}
