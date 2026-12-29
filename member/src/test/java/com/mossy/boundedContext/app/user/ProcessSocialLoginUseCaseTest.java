package com.mossy.boundedContext.app.user;

import com.mossy.boundedContext.app.mapper.UserMapper;
import com.mossy.boundedContext.domain.role.UserRole;
import com.mossy.boundedContext.domain.seller.Seller;
import com.mossy.boundedContext.domain.user.User;
import com.mossy.boundedContext.domain.user.UserSocialAccount;
import com.mossy.boundedContext.in.dto.OAuth2UserDto;
import com.mossy.boundedContext.out.repository.seller.SellerRepository;
import com.mossy.boundedContext.out.repository.user.RoleRepository;
import com.mossy.boundedContext.out.repository.user.UserRepository;
import com.mossy.boundedContext.out.repository.user.UserSocialAccountRepository;
import com.mossy.shared.member.domain.enums.UserStatus;
import com.mossy.shared.member.domain.role.Role;
import com.mossy.shared.member.domain.role.RoleCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ProcessSocialLoginUseCaseTest {

    @Mock UserRepository userRepository;
    @Mock UserSocialAccountRepository socialAccountRepository;
    @Mock RoleRepository roleRepository;
    @Mock SellerRepository sellerRepository;
    @Mock UserMapper mapper;
    @InjectMocks ProcessSocialLoginUseCase useCase;

    @Test
    @DisplayName("가입을 마친 소셜 전용 회원은 보상 요청이 와도 삭제하지 않는다")
    void activeSocialOnlyUserIsKept() {
        User user = User.builder().email("user@example.com").name("사용자")
                .password("").status(UserStatus.ACTIVE).build();
        given(userRepository.findById(1L)).willReturn(Optional.of(user));

        useCase.rollback(1L);

        verify(userRepository, never()).delete(any(User.class));
        verify(socialAccountRepository, never()).deleteAll(any());
    }

    @Test
    @DisplayName("추가정보 입력 전인 신규 소셜 회원은 보상 요청으로 삭제한다")
    void pendingUserIsDeleted() {
        User user = User.createFromOAuth2("user@example.com", "사용자");
        given(userRepository.findById(1L)).willReturn(Optional.of(user));

        useCase.rollback(1L);

        verify(userRepository).delete(user);
    }

    @Test
    @DisplayName("기존 판매자가 소셜로 로그인하면 역할과 sellerId를 함께 돌려준다")
    void sellerLoginReturnsSellerId() {
        User user = mock(User.class);
        UserRole userRole = userRole(RoleCode.USER);
        UserRole sellerRole = userRole(RoleCode.SELLER);
        given(user.getId()).willReturn(1L);
        given(user.getUserRoles()).willReturn(List.of(userRole, sellerRole));
        UserSocialAccount account = UserSocialAccount.builder().user(user).build();
        given(socialAccountRepository.findByProviderAndProviderId("google", "provider-id"))
                .willReturn(Optional.of(account));
        Seller seller = mock(Seller.class);
        given(seller.getId()).willReturn(10L);
        given(sellerRepository.findByUserId(1L)).willReturn(Optional.of(seller));

        useCase.execute(new OAuth2UserDto("provider-id", "google", "user@example.com", "사용자", null));

        verify(mapper).toSocialLoginResponse(user, List.of("USER", "SELLER"), 10L, false);
    }

    private UserRole userRole(RoleCode code) {
        Role role = mock(Role.class);
        given(role.getCode()).willReturn(code);
        UserRole userRole = mock(UserRole.class);
        given(userRole.getRole()).willReturn(role);
        return userRole;
    }
}
