package org.paybridge.dto.response;

import lombok.Builder;
import lombok.Getter;
import org.paybridge.domain.Payment;
import org.paybridge.domain.constant.PaymentStatus;

import java.time.LocalDateTime;

@Getter
@Builder
public class PaymentResponse {

    private Long paymentId;
    private Long orderId;
    private int amount;
    private PaymentStatus status;
    private LocalDateTime paidAt;

    public static PaymentResponse from(Payment payment) {
        return PaymentResponse.builder()
                .paymentId(payment.getId())
                .orderId(payment.getOrder().getId())
                .amount(payment.getAmount())
                .status(payment.getStatus())
                .paidAt(payment.getPaidAt())
                .build();
    }
}
