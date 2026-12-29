package com.mossy.boundedContext.app.user;

import com.mossy.boundedContext.app.mapper.UserMapper;
import com.mossy.boundedContext.domain.user.User;
import com.mossy.boundedContext.out.repository.user.RoleRepository;
import com.mossy.boundedContext.out.repository.user.UserRepository;
import com.mossy.boundedContext.out.repository.user.UserSocialAccountRepository;
import com.mossy.shared.member.domain.enums.UserStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ProcessSocialLoginUseCaseTest {

    @Mock UserRepository userRepository;
    @Mock UserSocialAccountRepository socialAccountRepository;
    @Mock RoleRepository roleRepository;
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
}
