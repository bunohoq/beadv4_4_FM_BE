package com.mossy.boundedContext.app;

import com.mossy.boundedContext.in.dto.response.TokenResponse;
import com.mossy.boundedContext.out.dto.OAuth2UserDTO;
import com.mossy.boundedContext.out.dto.response.SocialLonginResponse;
import com.mossy.boundedContext.out.external.MemberFeignClient;
import com.mossy.exception.DomainException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AuthFacadeTest {

    private static final OAuth2UserDTO SOCIAL_USER =
            new OAuth2UserDTO("provider-id", "google", "user@example.com", "사용자", null);

    @Mock LoginUseCase loginUseCase;
    @Mock LogoutUseCase logoutUseCase;
    @Mock IssueTokenUseCase issueTokenUseCase;
    @Mock ReissueTokenUseCase reissueTokenUseCase;
    @Mock MemberFeignClient memberFeignClient;
    @InjectMocks AuthFacade authFacade;

    @Test
    @DisplayName("기존 회원은 토큰 발급에 실패해도 보상 삭제를 호출하지 않는다")
    void existingUserIsNotRolledBack() {
        givenTokenIssueFails(false);

        assertThatThrownBy(() -> authFacade.upsertUserAndIssueToken(SOCIAL_USER))
                .isInstanceOf(DomainException.class);

        verify(memberFeignClient, never()).rollbackSocialLogin(anyLong());
    }

    @Test
    @DisplayName("신규 회원은 토큰 발급에 실패하면 보상 삭제를 호출한다")
    void newUserIsRolledBack() {
        givenTokenIssueFails(true);

        assertThatThrownBy(() -> authFacade.upsertUserAndIssueToken(SOCIAL_USER))
                .isInstanceOf(DomainException.class);

        verify(memberFeignClient).rollbackSocialLogin(1L);
    }

    @Test
    @DisplayName("판매자가 소셜로 로그인하면 판매자 역할과 sellerId로 토큰을 발급한다")
    void sellerKeepsRolesAndSellerId() {
        List<String> roles = List.of("USER", "SELLER");
        given(memberFeignClient.processSocialLogin(SOCIAL_USER)).willReturn(
                new SocialLonginResponse(1L, "user@example.com", "사용자", roles, 10L, false));
        given(issueTokenUseCase.execute(1L, roles, 10L)).willReturn(new TokenResponse("access", "refresh"));

        assertThat(authFacade.upsertUserAndIssueToken(SOCIAL_USER).accessToken()).isEqualTo("access");
    }

    private void givenTokenIssueFails(boolean isNewUser) {
        given(memberFeignClient.processSocialLogin(SOCIAL_USER)).willReturn(
                new SocialLonginResponse(1L, "user@example.com", "사용자", List.of("USER"), null, isNewUser));
        given(issueTokenUseCase.execute(anyLong(), any(), any()))
                .willThrow(new IllegalStateException("Redis 연결 실패"));
    }
}
