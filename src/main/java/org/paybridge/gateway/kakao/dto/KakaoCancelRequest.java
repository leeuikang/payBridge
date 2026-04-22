package org.paybridge.gateway.kakao.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class KakaoCancelRequest {

    private String tid;
    private int cancelAmount;
    private int cancelTaxFreeAmount;
}
