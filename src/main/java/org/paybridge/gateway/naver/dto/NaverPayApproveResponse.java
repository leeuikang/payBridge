package org.paybridge.gateway.naver.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class NaverPayApproveResponse {

    private String code;
    private String message;
    private Body body;

    @Getter
    @NoArgsConstructor
    public static class Body {
        private String paymentId;
        private Detail detail;
    }

    @Getter
    @NoArgsConstructor
    public static class Detail {
        private String merchantPayKey;
        private String payHistId;
        private int primaryPayAmount;
        private String primaryPayMeans;
    }

    public String getPayHistId() {
        if (body == null || body.getDetail() == null) {
            return null;
        }
        return body.getDetail().getPayHistId();
    }
}
