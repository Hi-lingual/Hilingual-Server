package org.sopt.controller.applemigration.util;


import io.jsonwebtoken.Jwts;
import lombok.RequiredArgsConstructor;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;

import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class AppleMigrationClient {

    private final AppleProperties props;
    private final WebClient web = WebClient.create("https://appleid.apple.com");

    /** .p8 값으로 client_secret(ES256 JWT) 생성 */
    public String clientSecret(AppleProperties.Team team) {
        try {
            String pem = team.privateKey()
                    .replace("\\n", "")
                    .replaceAll("-----(BEGIN|END) PRIVATE KEY-----", "")
                    .replaceAll("\\s", "");
            PrivateKey key = KeyFactory.getInstance("EC")
                    .generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(pem)));
            Instant now = Instant.now();
            return Jwts.builder()
                    .header().keyId(team.keyId()).and()
                    .issuer(team.teamId())
                    .subject(props.clientId())
                    .audience().single("https://appleid.apple.com")
                    .issuedAt(Date.from(now))
                    .expiration(Date.from(now.plus(Duration.ofHours(1))))
                    .signWith(key, Jwts.SIG.ES256)
                    .compact();
        } catch (Exception e) {
            throw new IllegalStateException("client_secret 생성 실패", e);
        }
    }

    public String accessToken(AppleProperties.Team team) {
        var form = baseForm(team);
        form.add("grant_type", "client_credentials");
        form.add("scope", "user.migration");
        return (String) post("/auth/token", null, form).get("access_token");
    }

    /** 팀A키: sub → transfer_sub */
    public String transferSub(String accessToken, String sub) {
        var form = baseForm(props.teamA());
        form.add("sub", sub);
        form.add("target", props.teamB().teamId());
        return (String) post("/auth/usermigrationinfo", accessToken, form).get("transfer_sub");
    }

    /** 팀B키: transfer_sub → 새 sub (+ email, is_private_email) */
    public Map<String, Object> exchange(String accessToken, String transferSub) {
        var form = baseForm(props.teamB());
        form.add("transfer_sub", transferSub);
        return post("/auth/usermigrationinfo", accessToken, form);
    }

    private MultiValueMap<String, String> baseForm(AppleProperties.Team team) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("client_id", props.clientId());
        form.add("client_secret", clientSecret(team));
        return form;
    }

    private Map<String, Object> post(String uri, String bearer, MultiValueMap<String, String> form) {
        return web.post().uri(uri)
                .headers(h -> { if (bearer != null) h.setBearerAuth(bearer); })
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(BodyInserters.fromFormData(form))
                .retrieve()
                .onStatus(HttpStatusCode::isError, r -> r.bodyToMono(String.class)
                        .map(body -> new IllegalStateException(r.statusCode() + " " + body)))
                .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {})
                .block(Duration.ofSeconds(10));
    }
}