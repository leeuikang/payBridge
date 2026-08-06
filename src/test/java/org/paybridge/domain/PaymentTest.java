package org.paybridge.domain;

import org.junit.jupiter.api.Test;
import org.paybridge.domain.constant.PaymentStatus;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentTest {

    private Payment buildPayment(PaymentStatus status) {
        return Payment.builder()
                .amount(10000)
                .status(status)
                .build();
    }

    @Test
    void complete_호출하면_상태가_COMPLETED이고_paidAt이_설정된다() {
        // Arrange
        Payment payment = buildPayment(PaymentStatus.PROCESSING);

        // Act
        payment.complete();

        // Assert
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(payment.getPaidAt()).isNotNull();
    }

    @Test
    void fail_호출하면_상태가_FAILED가_된다() {
        // Arrange
        Payment payment = buildPayment(PaymentStatus.PROCESSING);

        // Act
        payment.fail();

        // Assert
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.FAILED);
    }

    @Test
    void cancel_호출하면_상태가_CANCELLED가_된다() {
        // Arrange
        Payment payment = buildPayment(PaymentStatus.PROCESSING);

        // Act
        payment.cancel();

        // Assert
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.CANCELLED);
    }

    @Test
    void recordGatewaySuccess_호출하면_취소식별자와_canonical_거래ID가_반영된다() {
        // Arrange
        Payment payment = Payment.builder()
                .amount(10000)
                .status(PaymentStatus.PROCESSING)
                .gatewayPaymentKey("original_key")
                .build();

        // Act
        payment.recordGatewaySuccess("original_key", "canonical_tx_id");

        // Assert
        assertThat(payment.getGatewayPaymentKey()).isEqualTo("original_key");
        assertThat(payment.getGatewayTransactionId()).isEqualTo("canonical_tx_id");
    }

    @Test
    void recordGatewaySuccess_cancelReferenceId가_null이면_gatewayPaymentKey는_유지된다() {
        // Arrange
        Payment payment = Payment.builder()
                .amount(10000)
                .status(PaymentStatus.PROCESSING)
                .gatewayPaymentKey("original_key")
                .build();

        // Act
        payment.recordGatewaySuccess(null, "canonical_tx_id");

        // Assert
        assertThat(payment.getGatewayPaymentKey()).isEqualTo("original_key");
        assertThat(payment.getGatewayTransactionId()).isEqualTo("canonical_tx_id");
    }

    @Test
    void requestRefund_호출하면_상태가_REFUND_REQUESTED가_된다() {
        // Arrange
        Payment payment = buildPayment(PaymentStatus.COMPLETED);

        // Act
        payment.requestRefund();

        // Assert
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUND_REQUESTED);
    }
}
