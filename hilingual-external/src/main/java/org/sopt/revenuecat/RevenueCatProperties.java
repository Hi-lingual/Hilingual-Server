package org.sopt.revenuecat;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Setter
@Getter
@Configuration
@ConfigurationProperties(prefix = "revenuecat")
public class RevenueCatProperties {

    private String secretApiKey; // 서버 전용 secret 키, 앱에 넣는 public 키와 다름
    private String webhookAuthorization; // RevenueCat 대시보드 웹훅 설정의 Authorization 헤더 값과 같아야 함
}
