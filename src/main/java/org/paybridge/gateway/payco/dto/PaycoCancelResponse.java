package org.paybridge.gateway.payco.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class PaycoCancelResponse {

    private String code;
    private String message;
    private PaymentDetails paymentDetails;

    @Getter
    @NoArgsConstructor
    public static class PaymentDetails {
        private String cancelSeqNo;
    }

    public String getCancelSeqNo() {
        if (paymentDetails == null) {
            return null;
        }
        return paymentDetails.getCancelSeqNo();
    }
}
