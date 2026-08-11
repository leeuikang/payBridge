package org.paybridge.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.paybridge.domain.User;
import org.paybridge.dto.request.OrderItemRequest;
import org.paybridge.dto.request.OrderRequest;
import org.paybridge.dto.request.PaymentMethodRequest;
import org.paybridge.dto.request.PaymentRequest;
import org.paybridge.domain.constant.PaymentGatewayProvider;
import org.paybridge.domain.constant.PaymentMethodType;
import org.paybridge.gateway.toss.TossPaymentsClient;
import org.paybridge.gateway.toss.dto.TossCancelResponse;
import org.paybridge.gateway.toss.dto.TossPaymentConfirmResponse;
import org.paybridge.repository.PaymentRepository;
import org.paybridge.repository.UserRepository;
import org.paybridge.security.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@Transactional
class PaymentIntegrationTest {

    @Autowired
    private WebApplicationContext wac;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private TossPaymentsClient tossPaymentsClient;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private String token;
    private User testUser;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(wac)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        testUser = userRepository.save(User.builder()
                .email("payment-test@example.com")
                .name("결제테스터")
                .password(passwordEncoder.encode("password123"))
                .build());
        token = jwtTokenProvider.generateAccessToken(testUser.getId());
        given(tossPaymentsClient.confirm(any()))
                .willReturn(TossPaymentConfirmResponse.builder()
                        .paymentKey("toss_test_key")
                        .status("DONE")
                        .totalAmount(10000)
                        .build());
    }

    private Long createPaymentMethod() throws Exception {
        PaymentMethodRequest request = PaymentMethodRequest.builder()
                .type(PaymentMethodType.CARD)
                .gatewayProvider(PaymentGatewayProvider.TOSS)
                .cardNumber("1234567890121234")
                .isDefault(true)
                .build();
        MvcResult result = mockMvc.perform(post("/api/v1/payment-methods")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .at("/data/paymentMethodId").asLong();
    }

    private Long createOrder() throws Exception {
        OrderRequest request = OrderRequest.builder()
                .items(List.of(
                        OrderItemRequest.builder()
                                .productId(1L)
                                .quantity(1)
                                .unitPrice(10000)
                                .build()
                ))
                .shippingAddress("서울시 강남구 테헤란로")
                .build();
        MvcResult result = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .at("/data/orderId").asLong();
    }

    private Long pay(Long orderId, Long paymentMethodId) throws Exception {
        PaymentRequest request = PaymentRequest.builder()
                .orderId(orderId)
                .paymentMethodId(paymentMethodId)
                .amount(10000)
                .gatewayPaymentKey("toss_test_key")
                .build();
        MvcResult result = mockMvc.perform(post("/api/v1/payments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .at("/data/paymentId").asLong();
    }

    // ── 결제수단 테스트 ──────────────────────────────

    @Test
    void 결제수단_등록_후_목록에서_조회된다() throws Exception {
        // Arrange & Act
        createPaymentMethod();
        createPaymentMethod();

        // Assert
        mockMvc.perform(get("/api/v1/payment-methods")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));
    }

    @Test
    void 결제수단_등록_시_카드번호가_마스킹된다() throws Exception {
        // Act & Assert
        mockMvc.perform(post("/api/v1/payment-methods")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                PaymentMethodRequest.builder()
                                        .type(PaymentMethodType.CARD)
                                        .gatewayProvider(PaymentGatewayProvider.TOSS)
                                        .cardNumber("1234567890121234")
                                        .isDefault(false)
                                        .build())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.maskedNumber").value("************1234"));
    }

    @Test
    void 카드번호가_컬럼_길이를_초과하면_500이_아니라_400을_반환한다() throws Exception {
        // Act & Assert — masked_number는 VARCHAR(20)이므로 초과 입력은 저장 전에 걸러야 한다
        mockMvc.perform(post("/api/v1/payment-methods")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                PaymentMethodRequest.builder()
                                        .type(PaymentMethodType.CARD)
                                        .gatewayProvider(PaymentGatewayProvider.TOSS)
                                        .cardNumber("1".repeat(21))
                                        .isDefault(false)
                                        .build())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    }

    @Test
    void 기본_결제수단_설정_후_isDefault가_true가_된다() throws Exception {
        // Arrange
        Long pmId1 = createPaymentMethod();
        Long pmId2 = createPaymentMethod();

        // Act
        mockMvc.perform(patch("/api/v1/payment-methods/" + pmId2 + "/default")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        // Assert
        mockMvc.perform(get("/api/v1/payment-methods")
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.data[?(@.paymentMethodId == " + pmId2 + ")].isDefault").value(true));
    }

    @Test
    void 결제수단_삭제_후_목록에서_제거된다() throws Exception {
        // Arrange
        Long pmId = createPaymentMethod();

        // Act
        mockMvc.perform(delete("/api/v1/payment-methods/" + pmId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        // Assert
        mockMvc.perform(get("/api/v1/payment-methods")
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    // ── 결제 테스트 ──────────────────────────────────

    @Test
    void 결제_완료_후_상태가_COMPLETED다() throws Exception {
        // Arrange
        Long pmId = createPaymentMethod();
        Long orderId = createOrder();

        // Act & Assert
        mockMvc.perform(post("/api/v1/payments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                PaymentRequest.builder()
                                        .orderId(orderId)
                                        .paymentMethodId(pmId)
                                        .amount(10000)
                                        .gatewayPaymentKey("toss_test_key")
                                        .build())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.amount").value(10000));
    }

    @Test
    void 결제_완료_후_환불_신청_시_상태가_REFUND_REQUESTED가_된다() throws Exception {
        // Arrange
        Long pmId = createPaymentMethod();
        Long orderId = createOrder();
        Long paymentId = pay(orderId, pmId);

        // Act
        mockMvc.perform(patch("/api/v1/payments/" + paymentId + "/refund")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        // Assert
        mockMvc.perform(get("/api/v1/payments/" + paymentId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.data.status").value("REFUND_REQUESTED"));
    }

    @Test
    void 완료된_결제_취소_시_400을_반환한다() throws Exception {
        // Arrange
        Long pmId = createPaymentMethod();
        Long orderId = createOrder();
        Long paymentId = pay(orderId, pmId);

        // Act & Assert
        mockMvc.perform(patch("/api/v1/payments/" + paymentId + "/cancel")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void 결제_금액_불일치_시_400을_반환한다() throws Exception {
        // Arrange
        Long pmId = createPaymentMethod();
        Long orderId = createOrder();

        // Act & Assert
        mockMvc.perform(post("/api/v1/payments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                PaymentRequest.builder()
                                        .orderId(orderId)
                                        .paymentMethodId(pmId)
                                        .amount(5000)
                                        .gatewayPaymentKey("toss_test_key")
                                        .build())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void 취소된_주문은_결제할_수_없다() throws Exception {
        // Arrange
        Long pmId = createPaymentMethod();
        Long orderId = createOrder();
        mockMvc.perform(patch("/api/v1/orders/" + orderId + "/cancel")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        // Act & Assert
        mockMvc.perform(post("/api/v1/payments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                PaymentRequest.builder()
                                        .orderId(orderId)
                                        .paymentMethodId(pmId)
                                        .amount(10000)
                                        .gatewayPaymentKey("toss_test_key")
                                        .build())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("ORDER_NOT_PAYABLE"));

        // 취소된 주문이 결제로 되살아나지 않아야 한다
        mockMvc.perform(get("/api/v1/orders/" + orderId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
    }

    @Test
    void 주문이_이미_취소된_상태에서도_결제_취소가_DB에_반영된다() throws Exception {
        // Arrange — PG 타임아웃으로 결제를 PROCESSING 상태로 남긴다
        Long pmId = createPaymentMethod();
        Long orderId = createOrder();
        given(tossPaymentsClient.confirm(any())).willThrow(new RuntimeException("gateway timeout"));
        mockMvc.perform(post("/api/v1/payments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                PaymentRequest.builder()
                                        .orderId(orderId)
                                        .paymentMethodId(pmId)
                                        .amount(10000)
                                        .gatewayPaymentKey("toss_test_key")
                                        .build())))
                .andExpect(status().isGatewayTimeout());
        Long paymentId = paymentRepository.findByOrderId(orderId).orElseThrow().getId();

        // 주문을 먼저 취소해 둔다
        mockMvc.perform(patch("/api/v1/orders/" + orderId + "/cancel")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        given(tossPaymentsClient.cancel(any(), any())).willReturn(new TossCancelResponse());

        // Act — PG 취소는 성공하므로 DB에도 반드시 반영되어야 한다 (롤백되면 PG·DB 불일치)
        mockMvc.perform(patch("/api/v1/payments/" + paymentId + "/cancel")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        // Assert
        mockMvc.perform(get("/api/v1/payments/" + paymentId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
    }

    @Test
    void 결제_완료_시_주문_상태도_CONFIRMED로_변경된다() throws Exception {
        // Arrange
        Long pmId = createPaymentMethod();
        Long orderId = createOrder();

        // Act
        pay(orderId, pmId);

        // Assert
        mockMvc.perform(get("/api/v1/orders/" + orderId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));
    }
}
