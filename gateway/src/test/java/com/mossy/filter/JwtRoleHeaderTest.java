package com.mossy.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mossy.security.jwt.JwtProperties;
import com.mossy.security.jwt.JwtProvider;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class JwtRoleHeaderTest {

    private static final String SECRET = "test-only-secret-test-only-secret";

    private final JwtProvider jwtProvider = new JwtProvider(new JwtProperties(SECRET, 60_000, 60_000));
    private final GatewayFilter required =
            new JwtAuthenticationFilter(jwtProvider, new ObjectMapper()).apply(new JwtAuthenticationFilter.Config());
    private final GatewayFilter optional =
            new OptionalJwtAuthenticationFilter(jwtProvider).apply(new OptionalJwtAuthenticationFilter.Config());

    @Test
    @DisplayName("auth가 발급한 roles 클레임이 X-User-Role 헤더로 전달된다")
    void rolesAreForwarded() {
        String token = authToken(List.of("USER", "SELLER"));

        assertThat(forwardedHeaders(required, token).get("X-User-Role")).containsExactly("USER,SELLER");
        assertThat(forwardedHeaders(optional, token).get("X-User-Role")).containsExactly("USER,SELLER");
    }

    @Test
    @DisplayName("역할이 없는 토큰이면 클라이언트가 보낸 X-User-Role도 제거된다")
    void spoofedRoleIsRemoved() {
        String token = authToken(null);

        assertThat(forwardedHeaders(required, token).containsKey("X-User-Role")).isFalse();
        assertThat(forwardedHeaders(optional, token).containsKey("X-User-Role")).isFalse();
    }

    // auth 모듈의 JwtProvider와 같은 형식
    private String authToken(List<String> roles) {
        return Jwts.builder().subject("1").claim("roles", roles)
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8))).compact();
    }

    private HttpHeaders forwardedHeaders(GatewayFilter filter, String token) {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/")
                .header("Authorization", "Bearer " + token)
                .header("X-User-Role", "ADMIN"));
        AtomicReference<HttpHeaders> forwarded = new AtomicReference<>();
        filter.filter(exchange, next -> {
            forwarded.set(next.getRequest().getHeaders());
            return Mono.empty();
        }).block();
        assertThat(forwarded.get()).as("다음 필터로 전달된 요청").isNotNull();
        return forwarded.get();
    }
}
