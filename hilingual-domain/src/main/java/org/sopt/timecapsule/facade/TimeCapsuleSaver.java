package org.sopt.timecapsule.facade;

import lombok.RequiredArgsConstructor;
import org.sopt.timecapsule.domain.TimeCapsule;
import org.sopt.timecapsule.domain.TimeCapsuleTableConstants;
import org.sopt.timecapsule.exception.TimeCapsuleAlreadySealedException;
import org.sopt.timecapsule.exception.TimeCapsuleCoreErrorCode;
import org.sopt.timecapsule.repository.TimeCapsuleRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TimeCapsuleSaver {

    private final TimeCapsuleRepository timeCapsuleRepository;

    // 동시 요청으로 exists 검사를 함께 통과한 경우, DB 유니크 제약 위반을 409로 바꾼다
    public TimeCapsule save(final TimeCapsule timeCapsule) {
        try {
            return timeCapsuleRepository.saveAndFlush(timeCapsule);
        } catch (DataIntegrityViolationException e) {
            if (isUniqueViolation(e, TimeCapsuleTableConstants.UK_TIME_CAPSULE_USER_YEAR)) {
                throw new TimeCapsuleAlreadySealedException(TimeCapsuleCoreErrorCode.TIME_CAPSULE_ALREADY_SEALED);
            }
            throw e;
        }
    }

    private boolean isUniqueViolation(final DataIntegrityViolationException e, final String constraintName) {
        String msg = e.getMostSpecificCause().getMessage();
        return msg != null && msg.contains(constraintName);
    }
}
