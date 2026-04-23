package org.paybridge.gateway.naver.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class NaverPayWebhookPayload {

    public static final String STATUS_PAYMENT_COMPLETED = "PAYMENT_COMPLETED";
    public static final String STATUS_PAYMENT_CANCELLED = "PAYMENT_CANCELLED";

    private String paymentId;
    private String merchantPayKey;
    private String merchantUserKey;
    private String status;
}
