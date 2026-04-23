package org.paybridge.gateway.payco.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class PaycoWebhookPayload {

    public static final String STATUS_PAYMENT_COMPLETE = "PAYMENT_COMPLETE";
    public static final String STATUS_PAYMENT_CANCEL = "PAYMENT_CANCEL";

    private String status;
    private String orderNo;
    private String paySeqNo;
    private int totalAmt;
}
