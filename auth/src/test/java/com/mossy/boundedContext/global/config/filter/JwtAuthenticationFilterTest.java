package com.mossy.boundedContext.global.config.filter;

import com.mossy.boundedContext.global.jwt.JwtProperties;
import com.mossy.boundedContext.global.jwt.JwtProvider;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JwtAuthenticationFilterTest {

    private final JwtProvider jwtProvider =
            new JwtProvider(Jwts.SIG.HS256.key().build(), new JwtProperties("", 60_000, 60_000));

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("발급한 토큰의 모든 역할이 권한으로 등록된다")
    void allRolesBecomeAuthorities() throws Exception {
        assertThat(authoritiesOf(jwtProvider.createAccessToken(1L, List.of("USER", "SELLER"), 10L)))
                .containsExactly("ROLE_USER", "ROLE_SELLER");
    }

    @Test
    @DisplayName("역할이 없는 토큰은 USER 권한만 갖는다")
    void tokenWithoutRolesIsUser() throws Exception {
        assertThat(authoritiesOf(jwtProvider.createAccessToken(1L, null, null)))
                .containsExactly("ROLE_USER");
    }

    private List<String> authoritiesOf(String token) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + token);

        new JwtAuthenticationFilter(jwtProvider)
                .doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
    }
}
