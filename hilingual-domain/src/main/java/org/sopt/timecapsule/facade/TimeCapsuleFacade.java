package org.sopt.timecapsule.facade;

import lombok.RequiredArgsConstructor;
import org.sopt.timecapsule.domain.TimeCapsule;
import org.sopt.timecapsule.exception.TimeCapsuleAlreadySealedException;
import org.sopt.timecapsule.exception.TimeCapsuleCoreErrorCode;
import org.sopt.user.domain.User;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class TimeCapsuleFacade {

    private final TimeCapsuleRetriever timeCapsuleRetriever;
    private final TimeCapsuleSaver timeCapsuleSaver;

    public Optional<TimeCapsule> findTimeCapsule(final Long userId, final int year) {
        return timeCapsuleRetriever.find(userId, year);
    }

    public TimeCapsule seal(final User user, final int year, final String content) {
        if (timeCapsuleRetriever.exists(user.getId(), year)) {
            throw new TimeCapsuleAlreadySealedException(TimeCapsuleCoreErrorCode.TIME_CAPSULE_ALREADY_SEALED);
        }
        return timeCapsuleSaver.save(TimeCapsule.create(user, year, content));
    }
}
