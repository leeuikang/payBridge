package org.paybridge.domain.constant;

import lombok.Getter;

@Getter
public enum PaymentMethodType {

    CARD("카드"),
    BANK_TRANSFER("계좌이체"),
    VIRTUAL_ACCOUNT("가상계좌"),
    MOBILE("휴대폰 결제");

    private final String description;

    PaymentMethodType(String description) {
        this.description = description;
    }
}
