package org.sopt.user.facade;

import lombok.RequiredArgsConstructor;

import org.sopt.user.domain.User;
import org.sopt.user.exception.UserCoreErrorCode;
import org.sopt.user.exception.UserNotFoundException;
import org.sopt.user.repository.UserRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class UserRetriever {

    private final UserRepository userRepository;

    public Optional<User> findByProviderAndProviderId(final String provider, final String providerId){
        return userRepository.findByProviderAndProviderId(provider, providerId);
    };

    public User findByUserId(final long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(UserCoreErrorCode.USER_NOT_FOUND));
    }

    public User findByUserIdWithLock(final long userId) {
        return userRepository.findByIdWithLock(userId)
                .orElseThrow(() -> new UserNotFoundException(UserCoreErrorCode.USER_NOT_FOUND));
    }

    public boolean existsByProviderId(String providerId) {
        return userRepository.existsByProviderId(providerId);
    }

    public List<User> findByExternalIdIn(final List<String> externalIds) {
        return userRepository.findByExternalIdIn(externalIds);
    }

    public Optional<User> findByExternalId(final String externalId) {
        return userRepository.findByExternalId(externalId);
    }
}
