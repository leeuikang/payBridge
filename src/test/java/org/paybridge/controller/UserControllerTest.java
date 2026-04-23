package org.paybridge.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.paybridge.dto.request.RegisterRequest;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.security.UserPrincipal;
import org.paybridge.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willDoNothing;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class UserControllerTest {

    @Autowired
    private WebApplicationContext wac;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private UserService userService;

    private MockMvc mockMvc;
    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(wac)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        principal = new UserPrincipal(1L, "test@example.com", "encoded",
                List.of(new SimpleGrantedAuthority("ROLE_USER")), true);
    }

    @Test
    void register_유효한요청이면_201과유저정보를반환한다() throws Exception {
        // Arrange
        RegisterRequest request = RegisterRequest.builder()
                .email("test@example.com")
                .name("홍길동")
                .password("password123")
                .build();
        given(userService.register(any())).willAnswer(inv -> {
            RegisterRequest r = inv.getArgument(0);
            return org.paybridge.domain.User.builder()
                    .email(r.getEmail())
                    .name(r.getName())
                    .password("encoded")
                    .build();
        });

        // Act & Assert
        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value("test@example.com"))
                .andExpect(jsonPath("$.data.name").value("홍길동"));
    }

    @Test
    void register_중복이메일이면_409를반환한다() throws Exception {
        // Arrange
        RegisterRequest request = RegisterRequest.builder()
                .email("duplicate@example.com")
                .name("홍길동")
                .password("password123")
                .build();
        given(userService.register(any())).willThrow(new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS));

        // Act & Assert
        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void register_이메일이비어있으면_400을반환한다() throws Exception {
        // Arrange
        RegisterRequest request = RegisterRequest.builder()
                .email("")
                .name("홍길동")
                .password("password123")
                .build();

        // Act & Assert
        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void findById_존재하는유저이면_200과유저정보를반환한다() throws Exception {
        // Arrange
        given(userService.getProfile(1L, 1L)).willAnswer(inv ->
                org.paybridge.domain.User.builder()
                        .email("test@example.com")
                        .name("홍길동")
                        .password("encoded")
                        .build()
        );

        // Act & Assert
        mockMvc.perform(get("/api/v1/users/1")
                        .with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value("test@example.com"));
    }

    @Test
    void findById_존재하지않는유저이면_404를반환한다() throws Exception {
        // Arrange
        given(userService.getProfile(1L, 999L)).willThrow(new BusinessException(ErrorCode.USER_NOT_FOUND));

        // Act & Assert
        mockMvc.perform(get("/api/v1/users/999")
                        .with(user(principal)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void deactivate_성공이면_200을반환한다() throws Exception {
        // Arrange
        willDoNothing().given(userService).deactivate(1L, 1L);

        // Act & Assert
        mockMvc.perform(patch("/api/v1/users/1/deactivate")
                        .with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }
}
