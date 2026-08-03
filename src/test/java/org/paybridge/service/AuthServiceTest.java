package org.paybridge.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.paybridge.domain.User;
import org.paybridge.dto.request.LoginRequest;
import org.paybridge.dto.request.RefreshTokenRequest;
import org.paybridge.dto.response.TokenResponse;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.repository.UserRepository;
import org.paybridge.security.JwtTokenProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @InjectMocks
    private AuthService authService;

    @Test
    void login_유효한_자격증명이면_토큰을_반환한다() {
        // Arrange
        LoginRequest request = LoginRequest.builder()
                .email("test@example.com")
                .password("password123")
                .build();
        User user = User.builder().email("test@example.com").name("홍길동").password("encoded").build();

        given(userRepository.findByEmail("test@example.com")).willReturn(Optional.of(user));
        given(passwordEncoder.matches("password123", "encoded")).willReturn(true);
        given(jwtTokenProvider.generateAccessToken(user.getId())).willReturn("access-token");
        given(jwtTokenProvider.generateRefreshToken(user.getId())).willReturn("refresh-token");

        // Act
        TokenResponse result = authService.login(request);

        // Assert
        assertThat(result.getAccessToken()).isEqualTo("access-token");
        assertThat(result.getRefreshToken()).isEqualTo("refresh-token");
    }

    @Test
    void login_존재하지_않는_이메일이면_예외가_발생한다() {
        // Arrange
        LoginRequest request = LoginRequest.builder()
                .email("notfound@example.com")
                .password("password123")
                .build();
        given(userRepository.findByEmail("notfound@example.com")).willReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_CREDENTIALS);
    }

    @Test
    void login_비밀번호가_틀리면_예외가_발생한다() {
        // Arrange
        LoginRequest request = LoginRequest.builder()
                .email("test@example.com")
                .password("wrongPassword")
                .build();
        User user = User.builder().email("test@example.com").name("홍길동").password("encoded").build();

        given(userRepository.findByEmail("test@example.com")).willReturn(Optional.of(user));
        given(passwordEncoder.matches("wrongPassword", "encoded")).willReturn(false);

        // Act & Assert
        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_CREDENTIALS);
    }

    @Test
    void login_비활성_사용자면_예외가_발생한다() {
        // Arrange
        LoginRequest request = LoginRequest.builder()
                .email("test@example.com")
                .password("password123")
                .build();
        User user = User.builder().email("test@example.com").name("홍길동").password("encoded").build();
        user.deactivate();

        given(userRepository.findByEmail("test@example.com")).willReturn(Optional.of(user));
        given(passwordEncoder.matches("password123", "encoded")).willReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.USER_DEACTIVATED);
    }

    @Test
    void refresh_유효한_토큰이면_새_토큰을_반환한다() {
        // Arrange
        RefreshTokenRequest request = RefreshTokenRequest.builder()
                .refreshToken("valid-refresh-token")
                .build();
        User user = User.builder().email("test@example.com").name("홍길동").password("encoded").build();
        ReflectionTestUtils.setField(user, "id", 1L);

        given(jwtTokenProvider.getTokenType("valid-refresh-token")).willReturn(JwtTokenProvider.TOKEN_TYPE_REFRESH);
        given(jwtTokenProvider.getUserIdFromToken("valid-refresh-token")).willReturn(1L);
        given(userRepository.findById(1L)).willReturn(Optional.of(user));
        given(jwtTokenProvider.generateAccessToken(1L)).willReturn("new-access-token");
        given(jwtTokenProvider.generateRefreshToken(1L)).willReturn("new-refresh-token");

        // Act
        TokenResponse result = authService.refresh(request);

        // Assert
        assertThat(result.getAccessToken()).isEqualTo("new-access-token");
        assertThat(result.getRefreshToken()).isEqualTo("new-refresh-token");
        then(jwtTokenProvider).should().validateToken("valid-refresh-token");
    }

    @Test
    void refresh_access_토큰이면_예외가_발생한다() {
        // Arrange
        RefreshTokenRequest request = RefreshTokenRequest.builder()
                .refreshToken("an-access-token")
                .build();

        given(jwtTokenProvider.getTokenType("an-access-token")).willReturn(JwtTokenProvider.TOKEN_TYPE_ACCESS);

        // Act & Assert
        assertThatThrownBy(() -> authService.refresh(request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_TOKEN);
    }

    @Test
    void refresh_비활성_사용자면_예외가_발생한다() {
        // Arrange
        RefreshTokenRequest request = RefreshTokenRequest.builder()
                .refreshToken("valid-refresh-token")
                .build();
        User user = User.builder().email("test@example.com").name("홍길동").password("encoded").build();
        ReflectionTestUtils.setField(user, "id", 1L);
        user.deactivate();

        given(jwtTokenProvider.getTokenType("valid-refresh-token")).willReturn(JwtTokenProvider.TOKEN_TYPE_REFRESH);
        given(jwtTokenProvider.getUserIdFromToken("valid-refresh-token")).willReturn(1L);
        given(userRepository.findById(1L)).willReturn(Optional.of(user));

        // Act & Assert
        assertThatThrownBy(() -> authService.refresh(request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.USER_DEACTIVATED);
    }

    @Test
    void refresh_존재하지_않는_사용자면_예외가_발생한다() {
        // Arrange
        RefreshTokenRequest request = RefreshTokenRequest.builder()
                .refreshToken("valid-refresh-token")
                .build();

        given(jwtTokenProvider.getTokenType("valid-refresh-token")).willReturn(JwtTokenProvider.TOKEN_TYPE_REFRESH);
        given(jwtTokenProvider.getUserIdFromToken("valid-refresh-token")).willReturn(1L);
        given(userRepository.findById(1L)).willReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> authService.refresh(request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.USER_NOT_FOUND);
    }
}
