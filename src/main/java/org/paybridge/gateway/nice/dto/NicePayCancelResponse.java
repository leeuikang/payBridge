package org.paybridge.gateway.nice.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class NicePayCancelResponse {

    private String resultCode;
    private String resultMsg;
    private String tid;
    private String orderId;
    private int cancelAmt;
}
