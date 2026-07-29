package org.paybridge.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.paybridge.domain.PaymentMethod;
import org.paybridge.domain.constant.PaymentGatewayProvider;
import org.paybridge.domain.constant.PaymentMethodType;
import org.paybridge.dto.request.PaymentMethodRequest;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.security.UserPrincipal;
import org.paybridge.service.PaymentMethodService;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willDoNothing;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class PaymentMethodControllerTest {

    @Autowired
    private WebApplicationContext wac;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private PaymentMethodService paymentMethodService;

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

    private PaymentMethod buildPaymentMethod(Boolean isDefault) {
        return PaymentMethod.builder()
                .type(PaymentMethodType.CARD)
                .gatewayProvider(PaymentGatewayProvider.TOSS)
                .maskedNumber("************1234")
                .isDefault(isDefault)
                .build();
    }

    @Test
    void register_유효한요청이면_201을반환한다() throws Exception {
        // Arrange
        PaymentMethodRequest request = PaymentMethodRequest.builder()
                .type(PaymentMethodType.CARD)
                .gatewayProvider(PaymentGatewayProvider.TOSS)
                .cardNumber("1234567890121234")
                .isDefault(false)
                .build();
        given(paymentMethodService.register(eq(1L), any())).willReturn(buildPaymentMethod(false));

        // Act & Assert
        mockMvc.perform(post("/api/v1/payment-methods")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.type").value("CARD"))
                .andExpect(jsonPath("$.data.maskedNumber").value("************1234"));
    }

    @Test
    void register_인증없이요청이면_401을반환한다() throws Exception {
        // Arrange
        PaymentMethodRequest request = PaymentMethodRequest.builder()
                .type(PaymentMethodType.CARD)
                .gatewayProvider(PaymentGatewayProvider.TOSS)
                .cardNumber("1234567890121234")
                .isDefault(false)
                .build();

        // Act & Assert
        mockMvc.perform(post("/api/v1/payment-methods")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void findAllByUserId_결제수단목록을반환한다() throws Exception {
        // Arrange
        given(paymentMethodService.findAllByUserId(1L)).willReturn(List.of(
                buildPaymentMethod(true),
                buildPaymentMethod(false)
        ));

        // Act & Assert
        mockMvc.perform(get("/api/v1/payment-methods")
                        .with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));
    }

    @Test
    void setDefault_성공이면_200을반환한다() throws Exception {
        // Arrange
        willDoNothing().given(paymentMethodService).setDefault(1L, 1L);

        // Act & Assert
        mockMvc.perform(patch("/api/v1/payment-methods/1/default")
                        .with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void setDefault_존재하지않는결제수단이면_404를반환한다() throws Exception {
        // Arrange
        willThrow(new BusinessException(ErrorCode.PAYMENT_METHOD_NOT_FOUND))
                .given(paymentMethodService).setDefault(1L, 999L);

        // Act & Assert
        mockMvc.perform(patch("/api/v1/payment-methods/999/default")
                        .with(user(principal)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void delete_성공이면_200을반환한다() throws Exception {
        // Arrange
        willDoNothing().given(paymentMethodService).delete(1L, 1L);

        // Act & Assert
        mockMvc.perform(delete("/api/v1/payment-methods/1")
                        .with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void delete_존재하지않는결제수단이면_404를반환한다() throws Exception {
        // Arrange
        willThrow(new BusinessException(ErrorCode.PAYMENT_METHOD_NOT_FOUND))
                .given(paymentMethodService).delete(1L, 999L);

        // Act & Assert
        mockMvc.perform(delete("/api/v1/payment-methods/999")
                        .with(user(principal)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }
}
