package org.paybridge.gateway.toss;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.paybridge.domain.Order;
import org.paybridge.domain.Payment;
import org.paybridge.domain.constant.OrderStatus;
import org.paybridge.gateway.GatewayConstants;
import org.paybridge.domain.constant.PaymentGatewayProvider;
import org.paybridge.domain.constant.PaymentStatus;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.gateway.PaymentGatewayResult;
import org.paybridge.gateway.toss.dto.TossCancelResponse;
import org.paybridge.gateway.toss.dto.TossPaymentConfirmResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class TossPaymentsAdapterTest {

    @Mock
    private TossPaymentsClient tossPaymentsClient;

    @InjectMocks
    private TossPaymentsAdapter adapter;

    private Payment buildPayment() {
        Order order = Order.builder()
                .status(OrderStatus.PENDING)
                .totalAmount(10000)
                .shippingAddress("서울시 강남구")
                .build();
        return Payment.builder()
                .order(order)
                .amount(10000)
                .status(PaymentStatus.PROCESSING)
                .gatewayPaymentKey("toss_key_123")
                .build();
    }

    @Test
    void charge_성공시_PaymentGatewayResult_success를_반환한다() {
        // Arrange
        Payment payment = buildPayment();
        TossPaymentConfirmResponse response = TossPaymentConfirmResponse.builder()
                .paymentKey("toss_key_123")
                .status("DONE")
                .build();
        given(tossPaymentsClient.confirm(any())).willReturn(response);

        // Act
        PaymentGatewayResult result = adapter.charge(payment);

        // Assert
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getGatewayTransactionId()).isEqualTo("toss_key_123");
    }

    @Test
    void charge_실패시_PaymentGatewayResult_failure를_반환한다() {
        // Arrange
        Payment payment = buildPayment();
        given(tossPaymentsClient.confirm(any()))
                .willThrow(new BusinessException(ErrorCode.PAYMENT_GATEWAY_ERROR));

        // Act
        PaymentGatewayResult result = adapter.charge(payment);

        // Assert
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(ErrorCode.PAYMENT_GATEWAY_ERROR.name());
    }

    @Test
    void charge_네트워크오류시_GATEWAY_UNAVAILABLE_failure를_반환한다() {
        // Arrange
        Payment payment = buildPayment();
        given(tossPaymentsClient.confirm(any()))
                .willThrow(new RuntimeException("Connection refused"));

        // Act
        PaymentGatewayResult result = adapter.charge(payment);

        // Assert
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(GatewayConstants.GATEWAY_UNAVAILABLE);
    }

    @Test
    void cancel_성공시_PaymentGatewayResult_success를_반환한다() {
        // Arrange
        Payment payment = buildPayment();
        TossCancelResponse response = new TossCancelResponse();
        given(tossPaymentsClient.cancel(eq("toss_key_123"), any())).willReturn(response);

        // Act
        PaymentGatewayResult result = adapter.cancel(payment);

        // Assert
        assertThat(result.isSuccess()).isTrue();
    }

    @Test
    void supports_TOSS이면_true를_반환한다() {
        assertThat(adapter.supports(PaymentGatewayProvider.TOSS)).isTrue();
    }

    @Test
    void supports_TOSS가_아니면_false를_반환한다() {
        assertThat(adapter.supports(PaymentGatewayProvider.KAKAO)).isFalse();
    }
}
