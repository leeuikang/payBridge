package org.paybridge.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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

    // 길이 제약은 저장 컬럼 크기와 일치시킨다 — 초과 시 저장 단계의 500이 아니라 400으로 거른다
    // (cardNumber/accountNumber → payment_methods.masked_number VARCHAR(20), bankCode → bank_code VARCHAR(10))
    @Size(max = 20)
    private String cardNumber;

    @Size(max = 10)
    private String bankCode;

    @Size(max = 20)
    private String accountNumber;

    private Boolean isDefault;
}
