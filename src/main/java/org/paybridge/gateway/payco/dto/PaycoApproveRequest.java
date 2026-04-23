package org.paybridge.gateway.payco.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class PaycoApproveRequest {

    private String orderNo;
    private int totalAmt;
    private int taxableAmt;
    private int taxFreeAmt;
}
