package org.paybridge.gateway.naver.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class NaverPayCancelRequest {

    private String paymentId;
    private int cancelAmount;
    private int taxScopeAmount;
    private int taxExScopeAmount;
    private String cancelReason;
}
