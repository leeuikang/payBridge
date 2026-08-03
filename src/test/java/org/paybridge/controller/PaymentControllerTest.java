package org.paybridge.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.paybridge.domain.Order;
import org.paybridge.domain.Payment;
import org.paybridge.domain.constant.OrderStatus;
import org.paybridge.domain.constant.PaymentStatus;
import org.paybridge.dto.request.PaymentRequest;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.security.UserPrincipal;
import org.paybridge.service.PaymentService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class PaymentControllerTest {

    @Autowired
    private WebApplicationContext wac;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private PaymentService paymentService;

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

    private Payment buildPayment(PaymentStatus status) {
        Order order = Order.builder()
                .status(OrderStatus.PENDING)
                .totalAmount(10000)
                .shippingAddress("서울시 강남구")
                .build();
        return Payment.builder()
                .amount(10000)
                .status(status)
                .order(order)
                .build();
    }

    @Test
    void pay_유효한요청이면_201을반환한다() throws Exception {
        // Arrange
        PaymentRequest request = PaymentRequest.builder()
                .orderId(1L)
                .paymentMethodId(1L)
                .amount(10000)
                .gatewayPaymentKey("test-gateway-key")
                .build();
        given(paymentService.pay(eq(1L), any())).willReturn(buildPayment(PaymentStatus.COMPLETED));

        // Act & Assert
        mockMvc.perform(post("/api/v1/payments")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));
    }

    @Test
    void pay_금액이불일치하면_400을반환한다() throws Exception {
        // Arrange
        PaymentRequest request = PaymentRequest.builder()
                .orderId(1L)
                .paymentMethodId(1L)
                .amount(5000)
                .gatewayPaymentKey("test-gateway-key")
                .build();
        given(paymentService.pay(eq(1L), any())).willThrow(new BusinessException(ErrorCode.INVALID_PAYMENT_AMOUNT));

        // Act & Assert
        mockMvc.perform(post("/api/v1/payments")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void pay_인증없이요청이면_401을반환한다() throws Exception {
        // Arrange
        PaymentRequest request = PaymentRequest.builder()
                .orderId(1L)
                .paymentMethodId(1L)
                .amount(10000)
                .gatewayPaymentKey("test-gateway-key")
                .build();

        // Act & Assert
        mockMvc.perform(post("/api/v1/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void findById_존재하는결제면_200을반환한다() throws Exception {
        // Arrange
        given(paymentService.findById(1L, 1L)).willReturn(buildPayment(PaymentStatus.COMPLETED));

        // Act & Assert
        mockMvc.perform(get("/api/v1/payments/1")
                        .with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.amount").value(10000));
    }

    @Test
    void findById_존재하지않는결제면_404를반환한다() throws Exception {
        // Arrange
        given(paymentService.findById(1L, 999L)).willThrow(new BusinessException(ErrorCode.PAYMENT_NOT_FOUND));

        // Act & Assert
        mockMvc.perform(get("/api/v1/payments/999")
                        .with(user(principal)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void cancel_성공이면_200을반환한다() throws Exception {
        // Arrange
        willDoNothing().given(paymentService).cancel(1L, 1L);

        // Act & Assert
        mockMvc.perform(patch("/api/v1/payments/1/cancel")
                        .with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void cancel_이미완료된결제면_400을반환한다() throws Exception {
        // Arrange
        willThrow(new BusinessException(ErrorCode.PAYMENT_ALREADY_COMPLETED)).given(paymentService).cancel(1L, 1L);

        // Act & Assert
        mockMvc.perform(patch("/api/v1/payments/1/cancel")
                        .with(user(principal)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void requestRefund_완료된결제면_200을반환한다() throws Exception {
        // Arrange
        willDoNothing().given(paymentService).requestRefund(1L, 1L);

        // Act & Assert
        mockMvc.perform(patch("/api/v1/payments/1/refund")
                        .with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void requestRefund_완료되지않은결제면_400을반환한다() throws Exception {
        // Arrange
        willThrow(new BusinessException(ErrorCode.PAYMENT_REFUND_NOT_ALLOWED)).given(paymentService).requestRefund(1L, 1L);

        // Act & Assert
        mockMvc.perform(patch("/api/v1/payments/1/refund")
                        .with(user(principal)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }
}
