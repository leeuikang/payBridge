package org.paybridge.gateway.nice.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class NicePayApproveResponse {

    private String resultCode;
    private String resultMsg;
    private String tid;
    private String orderId;
    private int amount;
    private String paidAt;
}
