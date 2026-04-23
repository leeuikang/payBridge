package org.paybridge.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.paybridge.domain.User;
import org.paybridge.dto.request.RegisterRequest;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    @Test
    void findById_존재하는_사용자면_반환한다() {
        // Arrange
        User user = User.builder().email("test@example.com").name("홍길동").password("encoded").build();
        given(userRepository.findById(1L)).willReturn(Optional.of(user));

        // Act
        User result = userService.findById(1L);

        // Assert
        assertThat(result.getEmail()).isEqualTo("test@example.com");
    }

    @Test
    void findById_존재하지_않는_사용자면_예외가_발생한다() {
        // Arrange
        given(userRepository.findById(1L)).willReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> userService.findById(1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.USER_NOT_FOUND);
    }

    @Test
    void findByEmail_존재하는_이메일이면_반환한다() {
        // Arrange
        User user = User.builder().email("test@example.com").name("홍길동").password("encoded").build();
        given(userRepository.findByEmail("test@example.com")).willReturn(Optional.of(user));

        // Act
        User result = userService.findByEmail("test@example.com");

        // Assert
        assertThat(result.getEmail()).isEqualTo("test@example.com");
    }

    @Test
    void register_신규_이메일이면_저장된다() {
        // Arrange
        RegisterRequest request = RegisterRequest.builder()
                .email("new@example.com")
                .name("홍길동")
                .password("password123")
                .build();
        User savedUser = User.builder().email("new@example.com").name("홍길동").password("encoded").build();

        given(userRepository.existsByEmail("new@example.com")).willReturn(false);
        given(passwordEncoder.encode("password123")).willReturn("encoded");
        given(userRepository.save(any())).willReturn(savedUser);

        // Act
        User result = userService.register(request);

        // Assert
        assertThat(result.getEmail()).isEqualTo("new@example.com");
        then(userRepository).should().save(any());
    }

    @Test
    void register_중복_이메일이면_예외가_발생한다() {
        // Arrange
        RegisterRequest request = RegisterRequest.builder()
                .email("duplicate@example.com")
                .name("홍길동")
                .password("password123")
                .build();
        given(userRepository.existsByEmail("duplicate@example.com")).willReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> userService.register(request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EMAIL_ALREADY_EXISTS);
    }

    @Test
    void deactivate_사용자를_비활성화한다() {
        // Arrange
        User user = User.builder().email("test@example.com").name("홍길동").password("encoded").build();
        given(userRepository.findById(1L)).willReturn(Optional.of(user));

        // Act
        userService.deactivate(1L, 1L);

        // Assert
        assertThat(user.isActive()).isFalse();
    }

    @Test
    void deactivate_다른_사용자를_비활성화하면_예외가_발생한다() {
        // Act & Assert
        assertThatThrownBy(() -> userService.deactivate(2L, 1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCESS_DENIED);
    }

    @Test
    void getProfile_본인_프로필_조회는_성공한다() {
        // Arrange
        User user = User.builder().email("test@example.com").name("홍길동").password("encoded").build();
        given(userRepository.findById(1L)).willReturn(Optional.of(user));

        // Act
        User result = userService.getProfile(1L, 1L);

        // Assert
        assertThat(result.getEmail()).isEqualTo("test@example.com");
    }

    @Test
    void getProfile_타인_프로필_조회는_예외가_발생한다() {
        // Act & Assert
        assertThatThrownBy(() -> userService.getProfile(2L, 1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCESS_DENIED);
    }
}
