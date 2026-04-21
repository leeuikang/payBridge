package org.paybridge.dto.response;

import lombok.Builder;
import lombok.Getter;
import org.paybridge.domain.constant.PaymentMethodType;

@Getter
@Builder
public class PaymentMethodResponse {

    private Long paymentMethodId;
    private PaymentMethodType type;
    private String maskedNumber;
    private Boolean isDefault;
}
