package org.sopt.controller.auth.service;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.sopt.alarmpreference.facade.AlarmPreferenceFacade;
import org.sopt.context.TimezoneContextHolder;
import org.sopt.controller.applemigration.util.AppleSubWriter;
import org.sopt.controller.auth.dto.SocialLoginReq;
import org.sopt.controller.auth.dto.SocialLoginRes;
import org.sopt.controller.auth.exception.*;
import org.sopt.controller.auth.util.ApplePublicKeyList;
import org.sopt.controller.auth.util.GoogleOAuth2UserInfo;
import org.sopt.controller.auth.util.MyKeyLocator;
import org.sopt.controller.token.TokenService;
import org.sopt.device.dto.DeviceInfo;
import org.sopt.device.facade.DeviceFacade;
import org.sopt.diary.facade.DiaryFacade;
import org.sopt.exception.AuthErrorCode;
import org.sopt.exception.UnAuthorizedException;
import org.sopt.exception.code.GlobalErrorCode;
import org.sopt.jwt.auth.domain.type.AuthProvider;
import org.sopt.likeddiary.facade.LikedDiaryFacade;
import org.sopt.type.UserRole;
import org.sopt.user.domain.User;
import org.sopt.user.facade.UserFacade;
import org.sopt.user.repository.UserRepository;
import org.sopt.user.type.RegisterStatus;
import org.sopt.user.util.ExternalIdGenerator;
import org.sopt.userprofile.facade.UserProfileFacade;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.reactive.function.client.WebClient;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final TokenService tokenService;
    private final UserFacade userFacade;
    private final DiaryFacade diaryFacade;
    private final LikedDiaryFacade likedDiaryFacade;
    private final AlarmPreferenceFacade alarmPreferenceFacade;
    private final UserProfileFacade userProfileFacade;
    private final DeviceFacade deviceFacade;

    // TODO 이전 후 삭제
    private final UserRepository userRepository;
    AppleSubWriter appleSubWriter;

    private static final Integer PROVIDER_TOKEN_MIN_LENGTH = 101;

    @Value("${spring.security.oauth2.client.registration.google.client-id}")
    private String googleClientId;

    @Transactional
    public SocialLoginRes socialLogin(String providerToken, SocialLoginReq req) {
        if (providerToken == null || providerToken.length() < PROVIDER_TOKEN_MIN_LENGTH || req.role() != UserRole.USER) {
            throw new UnAuthorizedException(AuthErrorCode.UNAUTHORIZED);
        }

        if (!req.hasValidDeviceIdentifier()) {
            throw new InvalidUserInfoException(AuthApiErrorCode.INVALID_USER_INFO);
        }

        if (req.provider() == AuthProvider.GOOGLE) {
            return googleLogin(providerToken, req);
        }

        if (req.provider() == AuthProvider.APPLE) {
            // TODO 계정 이전 후 애플 로그인 정상화
            // return appleLogin(providerToken, req);
            throw new AppleServerErrorException(AuthApiErrorCode.AUTH_APPLE_SERVER_ERROR);
        }

        throw new InvalidProviderException(AuthApiErrorCode.INVALID_PROVIDER);
    }

    @Transactional
    public Void logout(Long userId, String accessToken) {
        String deviceUuid = tokenService.logout(accessToken);
        deviceFacade.clearFcmTokenByUuid(userId, deviceUuid);
        return null;
    }

    @Transactional
    public Void leave(Long userId, String accessToken) {
        // 토큰 삭제 및 무효화
        tokenService.leave(accessToken);

        // 해당 유저와 관계가 있던 모든 유저의 follower count, following count 변경
        userProfileFacade.decreaseFollowerCountOfFollowees(userId);
        userProfileFacade.decreaseFollowingCountOfFollowers(userId);

        // User 정보 Hard Delete
        likedDiaryFacade.deleteAllByUserId(userId); // LikedDiary 삭제
        diaryFacade.deleteAllByUserId(userId); // Diary, Recommend, DiaryFeedback 삭제

        alarmPreferenceFacade.deleteAllByUserId(userId); // AlarmPreference 삭제

        deviceFacade.deleteAllDevices(userId); // Device 삭제 (FCM 토큰 포함)

        userFacade.deleteUserById(userId); // user, userProfile, noticeDelivery 삭제

        return null;
    }

    private SocialLoginRes googleLogin(String providerToken, SocialLoginReq req) {

        GoogleIdToken.Payload payload = verifyGoogleIdentityToken(providerToken);
        if (payload == null) {
            throw new InvalidGoogleTokenException(AuthApiErrorCode.INVALID_GOOGLE_TOKEN);
        }

        GoogleOAuth2UserInfo userInfo = new GoogleOAuth2UserInfo(payload);
        String providerId = userInfo.id();

        return findUserAndIssueToken(providerId, req);
    }

    private SocialLoginRes appleLogin(String providerToken, SocialLoginReq req) {
        if (providerToken == null || providerToken.isEmpty()) {
            throw new UnAuthorizedException(GlobalErrorCode.UNAUTHORIZED);
        }

        Claims claims;
        try {
            MyKeyLocator myKeyLocator = new MyKeyLocator(getPublicKeys()); // 캐시된 키 목록 사용
            claims = Jwts.parser()
                    .keyLocator(myKeyLocator)
                    .build()
                    .parseSignedClaims(providerToken) // Apple ID Token
                    .getPayload();
        } catch (Exception e) {
            // 애플 ID Token 검증 실패
            throw new AppleServerErrorException(AuthApiErrorCode.AUTH_APPLE_SERVER_ERROR);
        }

        String providerId = claims.getSubject();
        relinkAppleUser(providerId, claims.get("transfer_sub", String.class));
        return findUserAndIssueToken(providerId, req);
    }

    // 배치에서 누락/실패한 유저가 로그인할 시 새 계정이 생기기 전에 기존 계정에 연결
    private void relinkAppleUser(String newSub, String transferSub) {
        if (transferSub == null) return;
        if (userRepository.existsByProviderAndProviderId("APPLE", newSub)) return;
        userRepository.findByProviderAndAppleTransferSub("APPLE", transferSub)
                .ifPresent(user -> appleSubWriter.migrate(user.getId(), newSub));
    }


    private SocialLoginRes findUserAndIssueToken(String providerId, SocialLoginReq req) {
        User user;
        Optional<User> optionalUser = userFacade.getByProviderAndProviderId(String.valueOf(req.provider()), providerId);

        // 이미 유저가 존재하는 경우
        if(optionalUser.isPresent()) {
            user = optionalUser.get();

            if(optionalUser.get().getIsDeleted()) {
                // 탈퇴한 회원인 경우 다시 회원 자격 복구
                user.revertDeleteUser();
            }

           TimezoneContextHolder.find().ifPresent(user::updatePrimaryTimezone);
            user = userFacade.save(user);

        } else {
            String initialZoneId = TimezoneContextHolder.find()
                    .filter(z -> ZoneId.getAvailableZoneIds().contains(z.getId()))
                    .orElse(TimezoneContextHolder.DEFAULT_ZONE)
                    .getId();

            user = User.builder()
                    .provider(String.valueOf(req.provider()))
                    .providerId(providerId)
                    .externalId(ExternalIdGenerator.generate(String.valueOf(req.provider()), providerId))
                    .notifyStatus(false)
                    .registerStatus(RegisterStatus.SOCIAL_LOGIN_COMPLETED)
                    .role(UserRole.USER)
                    .primaryTimezone(initialZoneId)
                    .build();

            user = userFacade.save(user);
        }

        if(StringUtils.hasText(req.deviceUuid())) {
            DeviceInfo deviceInfo = req.toDeviceInfo();
            deviceFacade.upsertDevice(user.getId(), deviceInfo);
        }

        return tokenService.issueToken(req, user.getId(), user.getRegisterStatus());
    }

    private GoogleIdToken.Payload verifyGoogleIdentityToken(String idTokenValue) {
        GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance())
                .setAudience(Collections.singletonList(googleClientId))
                .build();

        try {
            GoogleIdToken idToken = verifier.verify(idTokenValue);

            if (idToken != null) {
                return idToken.getPayload();
            } else {
                // 토큰 형식이 유효하지 않거나 검증에 실패한 경우
                throw new InvalidGoogleTokenException(AuthApiErrorCode.INVALID_GOOGLE_TOKEN);
            }
        } catch (GeneralSecurityException e) {
            // 암호화 관련 보안 예외
            // 클라이언트 ID 불일치, 토큰 위변조 가능성
            throw new InvalidGoogleTokenException(AuthApiErrorCode.INVALID_GOOGLE_TOKEN);
        } catch (IOException e) {
            // 네트워크 통신 예외
            // 구글 서버와 통신 중 발생한 문제
            throw new GoogleServerErrorException(AuthApiErrorCode.AUTH_GOOGLE_SERVER_ERROR);
        }
    }

    /*
     * Apple 공개 키를 JWKS 엔드포인트에서 조회
     */
    @Cacheable(value = "applePublicKeys", key = "'allKeys'") // key = "'allKeys'"를 사용하여 단일 캐시 엔트리로 관리
    public List<ApplePublicKeyList.ApplePublicKey> getPublicKeys() {
        try {
            ApplePublicKeyList response = WebClient.builder()
                    .baseUrl("https://appleid.apple.com")
                    .build()
                    .get()
                    .uri("/auth/keys")
                    .retrieve()
                    .bodyToMono(ApplePublicKeyList.class)
                    .block();

            // Apple JWKS 응답 비어 있는 경우
            if (response == null || response.keys() == null || response.keys().isEmpty()) {
                throw new AppleServerErrorException(AuthApiErrorCode.AUTH_APPLE_SERVER_ERROR);
            }

            return response.keys();
        } catch (Exception e) {
            // 공개 키 로드 실패
            throw new AppleServerErrorException(AuthApiErrorCode.AUTH_APPLE_SERVER_ERROR);
        }
    }
}
