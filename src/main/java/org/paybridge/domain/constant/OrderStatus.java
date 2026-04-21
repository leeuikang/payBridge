package org.paybridge.domain.constant;

import lombok.Getter;

@Getter
public enum OrderStatus {

    PENDING("주문 대기"),
    CONFIRMED("주문 확인"),
    SHIPPING("배송 중"),
    DELIVERED("배송 완료"),
    CANCELLED("주문 취소");

    private final String description;

    OrderStatus(String description) {
        this.description = description;
    }
}
