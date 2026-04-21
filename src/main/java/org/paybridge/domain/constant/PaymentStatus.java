package org.paybridge.domain.constant;

import lombok.Getter;

@Getter
public enum PaymentStatus {

    // 초기 상태
    PENDING("결제 대기"),
    PROCESSING("결제 처리 중"),

    // 완료 상태
    COMPLETED("결제 완료"),
    FAILED("결제 실패"),
    CANCELLED("결제 취소"),

    // 환불 상태
    REFUND_REQUESTED("환불 요청"),
    REFUNDING("환불 처리 중"),
    REFUNDED("환불 완료"),
    REFUND_FAILED("환불 실패"),

    // 분쟁/보류
    DISPUTED("분쟁 접수"),
    ON_HOLD("보류");

    private final String description;

    PaymentStatus(String description) {
        this.description = description;
    }

}
