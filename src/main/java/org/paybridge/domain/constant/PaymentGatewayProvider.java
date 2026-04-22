package org.paybridge.domain.constant;

import lombok.Getter;

@Getter
public enum PaymentGatewayProvider {

    TOSS("토스페이먼츠"),
    KAKAO("카카오페이"),
    NICE("나이스페이"),
    NAVER("네이버페이"),
    PAYCO("페이코");

    private final String description;

    PaymentGatewayProvider(String description) {
        this.description = description;
    }
}
