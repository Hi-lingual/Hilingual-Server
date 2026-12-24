package org.sopt.jwt.auth.web;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.sopt.exception.AuthErrorCode;
import org.sopt.jwt.core.JwtClaimsKeys;
import org.sopt.jwt.core.JwtTokenProvider;
import org.sopt.jwt.auth.authentication.UserAuthenticationFactory;
import org.sopt.jwt.support.AuthConstants;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * 2번째로 동작
 * */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider jwtTokenProvider;
    private final UserAuthenticationFactory userAuthenticationFactory;

    private static final AntPathMatcher PM = new AntPathMatcher();
    private static final List<String> SKIP = List.of(
            "/actuator/**",
            "/api/v1/users/reissue",
            "/test/jwt/token/issue",
            "/api/v1/auth/verify",
            "/test/jwt/token/issue",
            "/api/v1/auth/login",
            "/api/v1/users/profile/check",
            "/api/v1/admin/notices",
            "/api/v1/admin/notices/{noticeId}/delivery",
            "/api/v1/webhooks/revenuecat" // RevenueCat이 보낸 Authorization 헤더를 JWT로 파싱하지 않도록 제외함
    );

    @Override
    protected boolean shouldNotFilter(@NonNull HttpServletRequest request) {
        log.info("Request URI: {}", request.getRequestURI());

        String path = request.getServletPath();
        // SKIP 리스트에 있는 경로라면 true를 반환하여 필터가 실행되지 않도록 함
        return (SKIP.stream().anyMatch(p -> PM.match(p, path)));
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        try {
            final String token = jwtTokenProvider.getJwtFromRequest(request);

            if (StringUtils.hasText(token)) {
                Claims claims = jwtTokenProvider.parseAndVerify(token);
                String type = claims.get(JwtClaimsKeys.TYPE, String.class);

                if (JwtClaimsKeys.ACCESS.equals(type) || "ADMIN_STATIC".equals(type)) {
                    userAuthenticationFactory.authenticateUser(claims, request);
                }
            }
            filterChain.doFilter(request, response);

        } catch (ExpiredJwtException e) {
            Claims claims = e.getClaims();
            if ("ADMIN_STATIC".equals(claims.get("type"))) {
                userAuthenticationFactory.authenticateUser(claims, request);
                filterChain.doFilter(request, response);
            } else {
                request.setAttribute("exception", AuthErrorCode.EXPIRED_JWT_TOKEN);
                filterChain.doFilter(request, response);
            }
        } catch (Exception e) {
            request.setAttribute("exception", AuthErrorCode.INVALID_AUTH_HEADER);
            filterChain.doFilter(request, response);
        } finally {
            // 스레드 재사용 시 다른 요청 로그에 userId가 남지 않도록 제거
            MDC.remove(AuthConstants.MDC_USER_ID);
        }
    }
}