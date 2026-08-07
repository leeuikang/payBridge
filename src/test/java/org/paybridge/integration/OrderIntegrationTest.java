package org.paybridge.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.paybridge.domain.User;
import org.paybridge.dto.request.OrderItemRequest;
import org.paybridge.dto.request.OrderRequest;
import org.paybridge.repository.UserRepository;
import org.paybridge.security.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@Transactional
class OrderIntegrationTest {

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

    private String token;
    private User testUser;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(wac)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        testUser = userRepository.save(User.builder()
                .email("order-test@example.com")
                .name("주문테스터")
                .password(passwordEncoder.encode("password123"))
                .build());
        token = jwtTokenProvider.generateAccessToken(testUser.getId());
    }

    private OrderRequest buildOrderRequest() {
        return OrderRequest.builder()
                .items(List.of(
                        OrderItemRequest.builder()
                                .productId(1L)
                                .quantity(2)
                                .unitPrice(5000)
                                .build()
                ))
                .shippingAddress("서울시 강남구 테헤란로")
                .build();
    }

    private Long createOrder() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildOrderRequest())))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .at("/data/orderId").asLong();
    }

    @Test
    void 주문_생성_성공_시_201과_주문정보를_반환한다() throws Exception {
        // Act & Assert
        mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildOrderRequest())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.totalAmount").value(10000))
                .andExpect(jsonPath("$.data.shippingAddress").value("서울시 강남구 테헤란로"));
    }

    @Test
    void 생성된_주문을_ID로_조회할_수_있다() throws Exception {
        // Arrange
        Long orderId = createOrder();

        // Act & Assert
        mockMvc.perform(get("/api/v1/orders/" + orderId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderId").value(orderId))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.totalAmount").value(10000));
    }

    @Test
    void 내_주문_목록을_조회할_수_있다() throws Exception {
        // Arrange
        createOrder();
        createOrder();

        // Act & Assert
        mockMvc.perform(get("/api/v1/orders")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(2))
                .andExpect(jsonPath("$.data.totalElements").value(2));
    }

    @Test
    void 주문_확인_후_상태가_CONFIRMED로_변경된다() throws Exception {
        // Arrange
        Long orderId = createOrder();

        // Act
        mockMvc.perform(patch("/api/v1/orders/" + orderId + "/confirm")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // Assert
        mockMvc.perform(get("/api/v1/orders/" + orderId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));
    }

    @Test
    void 주문_취소_후_상태가_CANCELLED로_변경된다() throws Exception {
        // Arrange
        Long orderId = createOrder();

        // Act
        mockMvc.perform(patch("/api/v1/orders/" + orderId + "/cancel")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        // Assert
        mockMvc.perform(get("/api/v1/orders/" + orderId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
    }

    @Test
    void 이미_취소된_주문_재취소_시_400을_반환한다() throws Exception {
        // Arrange
        Long orderId = createOrder();
        mockMvc.perform(patch("/api/v1/orders/" + orderId + "/cancel")
                .header("Authorization", "Bearer " + token));

        // Act & Assert
        mockMvc.perform(patch("/api/v1/orders/" + orderId + "/cancel")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void 존재하지_않는_주문_조회_시_404를_반환한다() throws Exception {
        // Act & Assert
        mockMvc.perform(get("/api/v1/orders/99999")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void 인증_없이_주문_생성_시_401을_반환한다() throws Exception {
        // Act & Assert
        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildOrderRequest())))
                .andExpect(status().isUnauthorized());
    }
}
