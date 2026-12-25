package org.sopt.revenuecat.feign;

import feign.Request;
import feign.RequestInterceptor;
import lombok.RequiredArgsConstructor;
import org.sopt.revenuecat.RevenueCatProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;

import java.util.concurrent.TimeUnit;

// @Configuration을 붙이지 않음 (전역 등록 방지, OpenAIFeignConfig 주석 참고)
@RequiredArgsConstructor
public class RevenueCatFeignConfig {

    private static final long CONNECT_TIMEOUT_MILLIS = 3_000;
    private static final long READ_TIMEOUT_MILLIS = 5_000;

    private final RevenueCatProperties revenueCatProperties;

    @Bean
    public RequestInterceptor revenueCatRequestInterceptor() {
        return requestTemplate -> {
            requestTemplate.header("Authorization", "Bearer " + revenueCatProperties.getSecretApiKey());
            requestTemplate.header("Accept", MediaType.APPLICATION_JSON_VALUE);
        };
    }

    // 멤버십 시작 API에서 유저가 응답을 기다리므로 기본값(연결 10초, 읽기 60초)보다 짧게 둠
    @Bean
    public Request.Options revenueCatRequestOptions() {
        return new Request.Options(
                CONNECT_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS,
                READ_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS,
                true
        );
    }
}
