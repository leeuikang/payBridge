package org.paybridge.gateway.nice.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class NicePayWebhookPayload {

    public static final String RESULT_CODE_SUCCESS = "0000";
    public static final String STATUS_PAID = "paid";
    public static final String STATUS_CANCELLED = "cancelled";

    private String resultCode;
    private String resultMsg;
    private String tid;
    private String orderId;
    private int amount;
    private String status;
    private String paidAt;
}
