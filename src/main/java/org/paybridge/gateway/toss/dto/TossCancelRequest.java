package org.paybridge.gateway.toss.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class TossCancelRequest {

    private String cancelReason;
    private Integer cancelAmount;
}
