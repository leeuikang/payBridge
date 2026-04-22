package org.paybridge.gateway.kakao.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class KakaoPayWebhookPayload {

    public static final String STATUS_SUCCESS_PAYMENT = "SUCCESS_PAYMENT";
    public static final String STATUS_CANCEL_PAYMENT = "CANCEL_PAYMENT";

    private String cid;
    private String tid;
    private String status;

    @JsonProperty("partner_order_id")
    private String partnerOrderId;

    @JsonProperty("partner_user_id")
    private String partnerUserId;

    @JsonProperty("payment_method_type")
    private String paymentMethodType;

    @JsonProperty("created_at")
    private String createdAt;

    @JsonProperty("approved_at")
    private String approvedAt;
}
