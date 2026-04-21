package org.paybridge.dto.response;

import lombok.Builder;
import lombok.Getter;
import org.paybridge.domain.constant.OrderStatus;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Builder
public class OrderResponse {

    private Long orderId;
    private Long userId;
    private OrderStatus status;
    private List<OrderItemResponse> items;
    private int totalAmount;
    private String shippingAddress;
    private LocalDateTime createdAt;
}
