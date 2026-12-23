package org.sopt.openai.feign;

import feign.RequestInterceptor;
import lombok.RequiredArgsConstructor;
import org.sopt.openai.OpenAIProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;

// @Configuration을 붙이면 컴포넌트 스캔으로 전역 등록되어 다른 Feign 클라이언트에도 인증 헤더가 붙음
// @FeignClient(configuration = ...)으로만 사용함
@RequiredArgsConstructor
public class OpenAIFeignConfig {

    private final OpenAIProperties openAIProperties;

    @Bean
    public RequestInterceptor requestInterceptor() {
        return requestTemplate -> {
            requestTemplate.header("Authorization", "Bearer " + openAIProperties.getApiKey());
            requestTemplate.header("Content-Type", MediaType.APPLICATION_JSON_VALUE);
        };
    }
}
