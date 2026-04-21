package org.paybridge.domain;

import org.junit.jupiter.api.Test;
import org.paybridge.domain.constant.PaymentMethodType;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentMethodTest {

    private PaymentMethod buildPaymentMethod(Boolean isDefault) {
        return PaymentMethod.builder()
                .type(PaymentMethodType.CARD)
                .maskedNumber("************1234")
                .isDefault(isDefault)
                .build();
    }

    @Test
    void markAsDefault_호출하면_기본_결제수단이_된다() {
        // Arrange
        PaymentMethod paymentMethod = buildPaymentMethod(false);

        // Act
        paymentMethod.markAsDefault();

        // Assert
        assertThat(paymentMethod.getIsDefault()).isTrue();
    }

    @Test
    void unmarkAsDefault_호출하면_기본_결제수단이_해제된다() {
        // Arrange
        PaymentMethod paymentMethod = buildPaymentMethod(true);

        // Act
        paymentMethod.unmarkAsDefault();

        // Assert
        assertThat(paymentMethod.getIsDefault()).isFalse();
    }
}
