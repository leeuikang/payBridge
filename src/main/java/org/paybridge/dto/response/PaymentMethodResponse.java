package org.paybridge.dto.response;

import lombok.Builder;
import lombok.Getter;
import org.paybridge.domain.PaymentMethod;
import org.paybridge.domain.constant.PaymentGatewayProvider;
import org.paybridge.domain.constant.PaymentMethodType;

@Getter
@Builder
public class PaymentMethodResponse {

    private Long paymentMethodId;
    private PaymentMethodType type;
    private PaymentGatewayProvider gatewayProvider;
    private String maskedNumber;
    private Boolean isDefault;

    public static PaymentMethodResponse from(PaymentMethod paymentMethod) {
        return PaymentMethodResponse.builder()
                .paymentMethodId(paymentMethod.getId())
                .type(paymentMethod.getType())
                .gatewayProvider(paymentMethod.getGatewayProvider())
                .maskedNumber(paymentMethod.getMaskedNumber())
                .isDefault(paymentMethod.getIsDefault())
                .build();
    }
}
