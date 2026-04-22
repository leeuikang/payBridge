package org.paybridge.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.paybridge.domain.Order;
import org.paybridge.domain.User;
import org.paybridge.exception.ErrorCode;
import org.paybridge.domain.constant.OrderStatus;
import org.paybridge.dto.request.OrderItemRequest;
import org.paybridge.dto.request.OrderRequest;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.repository.OrderRepository;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private UserService userService;

    @InjectMocks
    private OrderService orderService;

    @Test
    void findById_존재하는_주문이면_반환한다() {
        // Arrange
        Order order = Order.builder().status(OrderStatus.PENDING).totalAmount(10000).shippingAddress("서울").build();
        given(orderRepository.findById(1L)).willReturn(Optional.of(order));

        // Act
        Order result = orderService.findById(1L);

        // Assert
        assertThat(result.getStatus()).isEqualTo(OrderStatus.PENDING);
    }

    @Test
    void findById_존재하지_않는_주문이면_예외가_발생한다() {
        // Arrange
        given(orderRepository.findById(1L)).willReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> orderService.findById(1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ORDER_NOT_FOUND);
    }

    @Test
    void create_주문이_정상_생성된다() {
        // Arrange
        User user = User.builder().email("test@example.com").name("홍길동").password("encoded").build();
        OrderRequest request = OrderRequest.builder()
                .items(List.of(OrderItemRequest.builder().productId(1L).quantity(2).unitPrice(5000).build()))
                .shippingAddress("서울시 강남구")
                .build();
        Order savedOrder = Order.builder()
                .user(user)
                .status(OrderStatus.PENDING)
                .totalAmount(10000)
                .shippingAddress("서울시 강남구")
                .build();

        given(userService.findById(1L)).willReturn(user);
        given(orderRepository.save(any())).willReturn(savedOrder);

        // Act
        Order result = orderService.create(1L, request);

        // Assert
        assertThat(result.getTotalAmount()).isEqualTo(10000);
        assertThat(result.getStatus()).isEqualTo(OrderStatus.PENDING);
    }

    @Test
    void confirm_주문_상태가_CONFIRMED로_변경된다() {
        // Arrange
        Order order = Order.builder().status(OrderStatus.PENDING).totalAmount(10000).shippingAddress("서울").build();
        given(orderRepository.findById(1L)).willReturn(Optional.of(order));

        // Act
        orderService.confirm(1L);

        // Assert
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void cancel_주문_상태가_CANCELLED로_변경된다() {
        // Arrange
        Order order = Order.builder().status(OrderStatus.PENDING).totalAmount(10000).shippingAddress("서울").build();
        given(orderRepository.findById(1L)).willReturn(Optional.of(order));

        // Act
        orderService.cancel(1L);

        // Assert
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void cancel_이미_취소된_주문이면_예외가_발생한다() {
        // Arrange
        Order order = Order.builder().status(OrderStatus.CANCELLED).totalAmount(10000).shippingAddress("서울").build();
        given(orderRepository.findById(1L)).willReturn(Optional.of(order));

        // Act & Assert
        assertThatThrownBy(() -> orderService.cancel(1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ORDER_ALREADY_CANCELLED);
    }

    @Test
    void confirmByUser_소유자이면_CONFIRMED로_변경된다() {
        // Arrange
        User user = User.builder().id(1L).email("test@example.com").name("홍길동").password("encoded").build();
        Order order = Order.builder().user(user).status(OrderStatus.PENDING).totalAmount(10000).shippingAddress("서울").build();
        given(orderRepository.findById(1L)).willReturn(Optional.of(order));

        // Act
        orderService.confirmByUser(1L, 1L);

        // Assert
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void confirmByUser_소유자가_아니면_예외가_발생한다() {
        // Arrange
        User user = User.builder().id(2L).email("other@example.com").name("타인").password("encoded").build();
        Order order = Order.builder().user(user).status(OrderStatus.PENDING).totalAmount(10000).shippingAddress("서울").build();
        given(orderRepository.findById(1L)).willReturn(Optional.of(order));

        // Act & Assert
        assertThatThrownBy(() -> orderService.confirmByUser(1L, 1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCESS_DENIED);
    }

    @Test
    void cancelByUser_소유자이면_CANCELLED로_변경된다() {
        // Arrange
        User user = User.builder().id(1L).email("test@example.com").name("홍길동").password("encoded").build();
        Order order = Order.builder().user(user).status(OrderStatus.PENDING).totalAmount(10000).shippingAddress("서울").build();
        given(orderRepository.findById(1L)).willReturn(Optional.of(order));

        // Act
        orderService.cancelByUser(1L, 1L);

        // Assert
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void cancelByUser_소유자가_아니면_예외가_발생한다() {
        // Arrange
        User user = User.builder().id(2L).email("other@example.com").name("타인").password("encoded").build();
        Order order = Order.builder().user(user).status(OrderStatus.PENDING).totalAmount(10000).shippingAddress("서울").build();
        given(orderRepository.findById(1L)).willReturn(Optional.of(order));

        // Act & Assert
        assertThatThrownBy(() -> orderService.cancelByUser(1L, 1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCESS_DENIED);
    }
}
