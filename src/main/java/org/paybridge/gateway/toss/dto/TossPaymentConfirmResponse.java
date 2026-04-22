package org.paybridge.gateway.toss.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TossPaymentConfirmResponse {

    private String paymentKey;
    private String orderId;
    private String status;
    private int totalAmount;
    private String method;
    private String requestedAt;
    private String approvedAt;
}
