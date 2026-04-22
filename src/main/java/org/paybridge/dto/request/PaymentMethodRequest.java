package org.paybridge.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.paybridge.domain.constant.PaymentGatewayProvider;
import org.paybridge.domain.constant.PaymentMethodType;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentMethodRequest {

    @NotNull
    private PaymentMethodType type;

    @NotNull
    private PaymentGatewayProvider gatewayProvider;

    private String cardNumber;
    private String bankCode;
    private String accountNumber;
    private Boolean isDefault;
}
