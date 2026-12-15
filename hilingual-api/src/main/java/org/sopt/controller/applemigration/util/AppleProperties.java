package org.sopt.controller.applemigration.util;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "apple.migration")
public record AppleProperties(
        String clientId,
        Team teamA,
        Team teamB
) {
    public record Team(
            String teamId,
            String keyId,
            String privateKey
    ) { }
}
