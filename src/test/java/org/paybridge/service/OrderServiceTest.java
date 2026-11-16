package org.paybridge.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.paybridge.domain.Order;
import org.paybridge.domain.User;
import org.paybridge.domain.constant.OrderStatus;
import org.paybridge.dto.request.OrderItemRequest;
import org.paybridge.dto.request.OrderRequest;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.repository.OrderRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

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
    void findByUserId_주문목록을_페이지로_반환하며_원래_페이지순서를_유지한다() {
        // Arrange
        User user = User.builder().id(1L).email("test@example.com").name("홍길동").password("encoded").build();
        Order order1 = Order.builder().user(user).status(OrderStatus.PENDING).totalAmount(10000).shippingAddress("서울").build();
        ReflectionTestUtils.setField(order1, "id", 1L);
        Order order2 = Order.builder().user(user).status(OrderStatus.CONFIRMED).totalAmount(20000).shippingAddress("서울").build();
        ReflectionTestUtils.setField(order2, "id", 2L);

        Pageable pageable = PageRequest.of(0, 20);
        given(orderRepository.findByUserId(1L, pageable))
                .willReturn(new PageImpl<>(List.of(order1, order2), pageable, 2));
        // 아이템 fetch join 재조회 결과가 다른 순서로 와도 원래 페이지 순서를 유지해야 함
        given(orderRepository.findByIdInWithItems(List.of(1L, 2L))).willReturn(List.of(order2, order1));

        // Act
        Page<Order> result = orderService.findByUserId(1L, pageable);

        // Assert
        assertThat(result.getContent()).containsExactly(order1, order2);
        assertThat(result.getTotalElements()).isEqualTo(2);
    }

    @Test
    void findByUserId_결과가_없으면_아이템_재조회를_생략한다() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 20);
        given(orderRepository.findByUserId(1L, pageable))
                .willReturn(new PageImpl<>(List.of(), pageable, 0));

        // Act
        Page<Order> result = orderService.findByUserId(1L, pageable);

        // Assert
        assertThat(result.getContent()).isEmpty();
        verify(orderRepository, never()).findByIdInWithItems(any());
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
    void cancelIfNotCancelled_주문_상태가_CANCELLED로_변경된다() {
        // Arrange
        Order order = Order.builder().status(OrderStatus.PENDING).totalAmount(10000).shippingAddress("서울").build();
        given(orderRepository.findById(1L)).willReturn(Optional.of(order));

        // Act
        orderService.cancelIfNotCancelled(1L);

        // Assert
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void cancelIfNotCancelled_이미_취소된_주문이면_예외없이_통과한다() {
        // Arrange — PG 취소 성공 후 호출되므로 여기서 예외가 나면 DB가 롤백되어 PG와 불일치한다
        Order order = Order.builder().status(OrderStatus.CANCELLED).totalAmount(10000).shippingAddress("서울").build();
        given(orderRepository.findById(1L)).willReturn(Optional.of(order));

        // Act & Assert
        assertThatCode(() -> orderService.cancelIfNotCancelled(1L)).doesNotThrowAnyException();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void confirmByUser_소유자이면_CONFIRMED로_변경된다() {
        // Arrange
        User user = User.builder().id(1L).email("test@example.com").name("홍길동").password("encoded").build();
        Order order = Order.builder().user(user).status(OrderStatus.PENDING).totalAmount(10000).shippingAddress("서울").build();
        given(orderRepository.findByIdWithUser(1L)).willReturn(Optional.of(order));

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
        given(orderRepository.findByIdWithUser(1L)).willReturn(Optional.of(order));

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
        given(orderRepository.findByIdWithUser(1L)).willReturn(Optional.of(order));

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
        given(orderRepository.findByIdWithUser(1L)).willReturn(Optional.of(order));

        // Act & Assert
        assertThatThrownBy(() -> orderService.cancelByUser(1L, 1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCESS_DENIED);
    }

    @Test
    void confirmIfNotCancelled_취소된_주문은_되살리지_않는다() {
        // Arrange
        Order order = Order.builder().status(OrderStatus.CANCELLED).totalAmount(10000).shippingAddress("서울").build();
        given(orderRepository.findById(1L)).willReturn(Optional.of(order));

        // Act
        orderService.confirmIfNotCancelled(1L);

        // Assert
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void confirmIfNotCancelled_PENDING_주문은_확정된다() {
        // Arrange
        Order order = Order.builder().status(OrderStatus.PENDING).totalAmount(10000).shippingAddress("서울").build();
        given(orderRepository.findById(1L)).willReturn(Optional.of(order));

        // Act
        orderService.confirmIfNotCancelled(1L);

        // Assert
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void confirmIfNotCancelled_이미_확정된_주문은_예외없이_통과한다() {
        // Arrange
        Order order = Order.builder().status(OrderStatus.CONFIRMED).totalAmount(10000).shippingAddress("서울").build();
        given(orderRepository.findById(1L)).willReturn(Optional.of(order));

        // Act & Assert
        assertThatCode(() -> orderService.confirmIfNotCancelled(1L)).doesNotThrowAnyException();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }
}
