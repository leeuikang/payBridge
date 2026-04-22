package org.paybridge.gateway.toss.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class TossWebhookPayload {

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
