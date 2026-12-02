package org.sopt.controller.slack.service;

import lombok.RequiredArgsConstructor;
import org.sopt.device.domain.Device;
import org.sopt.device.facade.DeviceFacade;
import org.sopt.user.domain.User;
import org.sopt.userprofile.domain.UserProfile;
import org.sopt.userprofile.facade.UserProfileFacade;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

@RequiredArgsConstructor
@Service
@Transactional
public class WebhookService {

    private static final String OS_IOS = "iOS";
    private static final String OS_ANDROID = "ANDROID";
    private static final String OS_UNKNOWN = "알 수 없음";

    @Value("${slack.webhook.url}")
    private String slackWebhookUrl;

    private final UserProfileFacade userProfileFacade;
    private final DeviceFacade deviceFacade;

    public void sendCompleteUserNotification(UserProfile userProfile) {
        final long totalMembers = userProfileFacade.count();
        final User user = userProfile.getUser();

        String message = "✏️하이링구얼 신규 회원✏️"
                + "\n🔸닉네임 : " + userProfile.getNickname()
                + "\n🔸현재 가입 유저 수 : " + totalMembers + "명"
                + "\n🔸플랫폼 : " + user.getProvider()
                + "\n🔸OS : " + resolveOs(user);
        sendSlackWebhook(message);
    }

    // 로그인 시 저장된 기기 정보 중 osType이 있는 가장 최근 기기 기준
    private String resolveOs(User user) {
        return deviceFacade.findAllByUserId(user.getId()).stream()
                .filter(device -> StringUtils.hasText(device.getOsType()))
                .max(Comparator.comparing(Device::getUpdatedAt,
                        Comparator.nullsFirst(Comparator.naturalOrder())))
                .map(device -> formatOs(device.getOsType()))
                .orElseGet(() -> estimateOsByProvider(user.getProvider()));
    }

    private String formatOs(String osType) {
        return switch (osType.trim().toUpperCase(Locale.ROOT)) {
            case "IOS", "IPADOS" -> OS_IOS;
            case "ANDROID" -> OS_ANDROID;
            default -> osType;
        };
    }

    // osType이 없는 경우
    // - APPLE: 애플 로그인은 iOS 전용
    // - GOOGLE: 안드로이드는 로그인 요청에 osType을 보내지 않음(디바이스 API로 이전, Soft Migration)
    //   iOS는 로그인 요청에 osType을 보내므로 null이면 안드로이드로 판단
    //   iOS가 로그인 요청에서 osType을 제거하면 재검토 필요
    private String estimateOsByProvider(String provider) {
        if ("APPLE".equals(provider)) {
            return OS_IOS;
        }
        if ("GOOGLE".equals(provider)) {
            return OS_ANDROID;
        }
        return OS_UNKNOWN;
    }

    private void sendSlackWebhook(String message) {
        RestTemplate restTemplate = new RestTemplate();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        Map<String, String> body = new HashMap<>();
        body.put("text", message);

        HttpEntity<Map<String, String>> requestEntity = new HttpEntity<>(body, headers);
        restTemplate.postForEntity(slackWebhookUrl, requestEntity, String.class);
    }
}
