package org.sopt.timecapsule.repository;

import org.sopt.timecapsule.domain.TimeCapsule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TimeCapsuleRepository extends JpaRepository<TimeCapsule, Long> {

    boolean existsByUserIdAndYear(Long userId, Integer year);

    Optional<TimeCapsule> findByUserIdAndYear(Long userId, Integer year);
}
