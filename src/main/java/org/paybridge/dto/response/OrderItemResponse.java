package org.paybridge.dto.response;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class OrderItemResponse {

    private Long productId;
    private int quantity;
    private int unitPrice;
    private int subtotal;
}
