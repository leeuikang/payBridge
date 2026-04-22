package org.paybridge.gateway.toss.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class TossWebhookPayload {

    public static final String EVENT_PAYMENT_STATUS_CHANGED = "PAYMENT_STATUS_CHANGED";
    public static final String STATUS_DONE = "DONE";
    public static final String STATUS_CANCELED = "CANCELED";

    private String eventType;
    private String createdAt;
    private TossWebhookData data;

    @Getter
    @NoArgsConstructor
    public static class TossWebhookData {
        private String paymentKey;
        private String orderId;
        private String status;
    }
}
