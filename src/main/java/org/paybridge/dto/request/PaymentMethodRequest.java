package org.paybridge.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.paybridge.domain.constant.PaymentMethodType;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentMethodRequest {

    private PaymentMethodType type;
    private String cardNumber;
    private String bankCode;
    private String accountNumber;
    private boolean isDefault;
}
