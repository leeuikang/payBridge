package org.paybridge.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.paybridge.domain.Order;
import org.paybridge.domain.User;
import org.paybridge.domain.constant.OrderStatus;
import org.paybridge.dto.request.OrderItemRequest;
import org.paybridge.dto.request.OrderRequest;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.security.UserPrincipal;
import org.paybridge.service.OrderService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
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
class OrderControllerTest {

    @Autowired
    private WebApplicationContext wac;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private OrderService orderService;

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

    private Order buildOrder(OrderStatus status) {
        User user = User.builder()
                .email("test@example.com")
                .name("홍길동")
                .password("encoded")
                .build();
        return Order.builder()
                .status(status)
                .totalAmount(10000)
                .shippingAddress("서울시 강남구")
                .user(user)
                .build();
    }

    @Test
    void create_유효한요청이면_201을반환한다() throws Exception {
        // Arrange
        OrderRequest request = OrderRequest.builder()
                .items(List.of(OrderItemRequest.builder().productId(1L).quantity(2).unitPrice(5000).build()))
                .shippingAddress("서울시 강남구")
                .build();
        given(orderService.create(eq(1L), any())).willReturn(buildOrder(OrderStatus.PENDING));

        // Act & Assert
        mockMvc.perform(post("/api/v1/orders")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("PENDING"));
    }

    @Test
    void create_인증없이요청이면_401을반환한다() throws Exception {
        // Arrange
        OrderRequest request = OrderRequest.builder()
                .items(List.of(OrderItemRequest.builder().productId(1L).quantity(1).unitPrice(10000).build()))
                .shippingAddress("서울시 강남구")
                .build();

        // Act & Assert
        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void findById_존재하는주문이면_200을반환한다() throws Exception {
        // Arrange
        given(orderService.findByIdWithOwnershipCheck(1L, 1L)).willReturn(buildOrder(OrderStatus.PENDING));

        // Act & Assert
        mockMvc.perform(get("/api/v1/orders/1")
                        .with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalAmount").value(10000));
    }

    @Test
    void findById_존재하지않는주문이면_404를반환한다() throws Exception {
        // Arrange
        given(orderService.findByIdWithOwnershipCheck(1L, 999L)).willThrow(new BusinessException(ErrorCode.ORDER_NOT_FOUND));

        // Act & Assert
        mockMvc.perform(get("/api/v1/orders/999")
                        .with(user(principal)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void findByUserId_인증된유저의주문목록을반환한다() throws Exception {
        // Arrange
        List<Order> orders = List.of(
                buildOrder(OrderStatus.PENDING),
                buildOrder(OrderStatus.CONFIRMED)
        );
        given(orderService.findByUserId(eq(1L), any()))
                .willReturn(new PageImpl<>(orders, PageRequest.of(0, 20), orders.size()));

        // Act & Assert
        mockMvc.perform(get("/api/v1/orders")
                        .with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(2))
                .andExpect(jsonPath("$.data.totalElements").value(2));
    }

    @Test
    void confirm_성공이면_200을반환한다() throws Exception {
        // Arrange
        willDoNothing().given(orderService).confirmByUser(1L, 1L);

        // Act & Assert
        mockMvc.perform(patch("/api/v1/orders/1/confirm")
                        .with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void cancel_성공이면_200을반환한다() throws Exception {
        // Arrange
        willDoNothing().given(orderService).cancelByUser(1L, 1L);

        // Act & Assert
        mockMvc.perform(patch("/api/v1/orders/1/cancel")
                        .with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void cancel_이미취소된주문이면_400을반환한다() throws Exception {
        // Arrange
        willThrow(new BusinessException(ErrorCode.ORDER_ALREADY_CANCELLED)).given(orderService).cancelByUser(1L, 1L);

        // Act & Assert
        mockMvc.perform(patch("/api/v1/orders/1/cancel")
                        .with(user(principal)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }
}
