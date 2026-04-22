package org.paybridge.gateway.toss.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class TossPaymentConfirmRequest {

    private String paymentKey;
    private String orderId;
    private int amount;
}
