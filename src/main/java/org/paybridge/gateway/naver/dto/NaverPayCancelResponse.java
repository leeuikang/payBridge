package org.paybridge.gateway.naver.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class NaverPayCancelResponse {

    private String code;
    private String message;
    private Body body;

    @Getter
    @NoArgsConstructor
    public static class Body {
        private String paymentId;
        private String cancelHistId;
        private int currentCancelAmount;
    }

    public String getCancelHistId() {
        if (body == null) {
            return null;
        }
        return body.getCancelHistId();
    }
}
