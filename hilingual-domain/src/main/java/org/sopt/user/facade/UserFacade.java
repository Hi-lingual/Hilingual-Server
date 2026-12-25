package org.sopt.user.facade;

import lombok.RequiredArgsConstructor;
import org.sopt.user.domain.User;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class UserFacade {

    private final UserRetriever userRetriever;
    private final UserSaver userSaver;
    private final UserRemover userRemover;

    public Optional<User> getByProviderAndProviderId(final String provider, final String providerId) {
        return userRetriever.findByProviderAndProviderId(provider, providerId);
    }

    public User getUserById(final long userId) {
        return userRetriever.findByUserId(userId);
    }

    public User getUserByIdWithLock(final long userId){
        return userRetriever.findByUserIdWithLock(userId);
    }

    public User save(final User user){
        return userSaver.save(user);
    }

    public void deleteUserById(final long userId) {
        userRemover.deleteUserById(userId);
    }

    public boolean existsByProviderId(final String providerId) {
        return userRetriever.existsByProviderId(providerId);
    }

    public List<User> getByExternalIdIn(final List<String> externalIds) {
        return userRetriever.findByExternalIdIn(externalIds);
    }

    // 탈퇴한 유저의 웹훅도 올 수 있으므로 예외 대신 Optional로 반환함
    public Optional<User> findByExternalId(final String externalId) {
        return userRetriever.findByExternalId(externalId);
    }
}