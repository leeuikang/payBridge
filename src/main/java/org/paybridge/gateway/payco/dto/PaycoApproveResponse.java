package org.paybridge.gateway.payco.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class PaycoApproveResponse {

    private String code;
    private String message;
    private PaymentDetails paymentDetails;

    @Getter
    @NoArgsConstructor
    public static class PaymentDetails {
        private String paySeqNo;
        private String orderNo;
        private int totalAmt;
    }

    public String getPaySeqNo() {
        if (paymentDetails == null) {
            return null;
        }
        return paymentDetails.getPaySeqNo();
    }
}
