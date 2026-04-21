package org.paybridge.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.paybridge.domain.User;
import org.paybridge.dto.request.LoginRequest;
import org.paybridge.dto.request.RefreshTokenRequest;
import org.paybridge.dto.request.RegisterRequest;
import org.paybridge.repository.UserRepository;
import org.paybridge.security.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@Transactional
class UserAuthIntegrationTest {

    @Autowired
    private WebApplicationContext wac;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(wac)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    @Test
    void 회원가입_성공_시_201과_유저정보를_반환한다() throws Exception {
        // Arrange
        RegisterRequest request = RegisterRequest.builder()
                .email("new@example.com")
                .name("신규유저")
                .password("password123")
                .build();

        // Act & Assert
        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value("new@example.com"))
                .andExpect(jsonPath("$.data.name").value("신규유저"))
                .andExpect(jsonPath("$.data.active").value(true));
    }

    @Test
    void 중복_이메일로_회원가입_시_409를_반환한다() throws Exception {
        // Arrange
        userRepository.save(User.builder()
                .email("existing@example.com")
                .name("기존유저")
                .password(passwordEncoder.encode("password123"))
                .build());
        RegisterRequest request = RegisterRequest.builder()
                .email("existing@example.com")
                .name("신규유저")
                .password("password123")
                .build();

        // Act & Assert
        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void 로그인_성공_시_JWT_토큰을_반환한다() throws Exception {
        // Arrange
        userRepository.save(User.builder()
                .email("test@example.com")
                .name("테스터")
                .password(passwordEncoder.encode("password123"))
                .build());
        LoginRequest request = LoginRequest.builder()
                .email("test@example.com")
                .password("password123")
                .build();

        // Act & Assert
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty());
    }

    @Test
    void 잘못된_비밀번호로_로그인_시_401을_반환한다() throws Exception {
        // Arrange
        userRepository.save(User.builder()
                .email("test@example.com")
                .name("테스터")
                .password(passwordEncoder.encode("correctPassword"))
                .build());
        LoginRequest request = LoginRequest.builder()
                .email("test@example.com")
                .password("wrongPassword")
                .build();

        // Act & Assert
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void 유효한_토큰으로_유저정보를_조회할_수_있다() throws Exception {
        // Arrange
        User user = userRepository.save(User.builder()
                .email("test@example.com")
                .name("테스터")
                .password(passwordEncoder.encode("password123"))
                .build());
        String token = jwtTokenProvider.generateAccessToken(user.getId());

        // Act & Assert
        mockMvc.perform(get("/api/v1/users/" + user.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("test@example.com"))
                .andExpect(jsonPath("$.data.name").value("테스터"));
    }

    @Test
    void 유효한_리프레시_토큰으로_새_토큰을_발급받는다() throws Exception {
        // Arrange
        User user = userRepository.save(User.builder()
                .email("test@example.com")
                .name("테스터")
                .password(passwordEncoder.encode("password123"))
                .build());
        String refreshToken = jwtTokenProvider.generateRefreshToken(user.getId());
        RefreshTokenRequest request = RefreshTokenRequest.builder()
                .refreshToken(refreshToken)
                .build();

        // Act & Assert
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty());
    }
}
