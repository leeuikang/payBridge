package org.paybridge.gateway.kakao.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class KakaoPayApproveRequest {

    private String tid;
    private String partnerOrderId;
    private String partnerUserId;
    private String pgToken;
}
