package org.paybridge.gateway.naver.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class NaverPayApproveRequest {

    private String paymentId;
    private String merchantPayKey;
    private String merchantUserKey;
    private int totalPayAmount;
    private int taxScopeAmount;
    private int taxExScopeAmount;
}
