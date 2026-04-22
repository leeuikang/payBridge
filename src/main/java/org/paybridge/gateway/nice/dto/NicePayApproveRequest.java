package org.paybridge.gateway.nice.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class NicePayApproveRequest {

    private int amount;
}
