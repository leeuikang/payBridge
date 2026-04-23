package org.paybridge.gateway.payco.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class PaycoCancelRequest {

    private String orderNo;
    private int cancelAmt;
    private String cancelMsg;
}
