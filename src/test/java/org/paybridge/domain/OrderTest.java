package org.paybridge.domain;

import org.junit.jupiter.api.Test;
import org.paybridge.domain.constant.OrderStatus;

import static org.assertj.core.api.Assertions.assertThat;

class OrderTest {

    private Order buildOrder(OrderStatus status) {
        return Order.builder()
                .status(status)
                .totalAmount(10000)
                .shippingAddress("서울시 강남구")
                .build();
    }

    @Test
    void confirm_호출하면_상태가_CONFIRMED가_된다() {
        // Arrange
        Order order = buildOrder(OrderStatus.PENDING);

        // Act
        order.confirm();

        // Assert
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void cancel_호출하면_상태가_CANCELLED가_된다() {
        // Arrange
        Order order = buildOrder(OrderStatus.PENDING);

        // Act
        order.cancel();

        // Assert
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void startShipping_호출하면_상태가_SHIPPING이_된다() {
        // Arrange
        Order order = buildOrder(OrderStatus.CONFIRMED);

        // Act
        order.startShipping();

        // Assert
        assertThat(order.getStatus()).isEqualTo(OrderStatus.SHIPPING);
    }

    @Test
    void complete_호출하면_상태가_DELIVERED가_된다() {
        // Arrange
        Order order = buildOrder(OrderStatus.SHIPPING);

        // Act
        order.complete();

        // Assert
        assertThat(order.getStatus()).isEqualTo(OrderStatus.DELIVERED);
    }

    @Test
    void addItem_호출하면_orderItems에_추가된다() {
        // Arrange
        Order order = buildOrder(OrderStatus.PENDING);
        OrderItem item = OrderItem.builder()
                .productId(1L)
                .quantity(2)
                .unitPrice(5000)
                .subtotal(10000)
                .build();

        // Act
        order.addItem(item);

        // Assert
        assertThat(order.getOrderItems()).hasSize(1);
        assertThat(order.getOrderItems().get(0).getProductId()).isEqualTo(1L);
    }
}
