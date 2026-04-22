package org.paybridge.gateway.nice.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class NicePayCancelRequest {

    private String reason;
    private int cancelAmt;
}
