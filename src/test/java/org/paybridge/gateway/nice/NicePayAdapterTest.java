package org.paybridge.gateway.nice;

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
import org.paybridge.gateway.nice.dto.NicePayApproveResponse;
import org.paybridge.gateway.nice.dto.NicePayCancelResponse;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class NicePayAdapterTest {

    @Mock
    private NicePayClient nicePayClient;

    @InjectMocks
    private NicePayAdapter adapter;

    private Payment buildPayment(String tid) {
        Order order = Order.builder()
                .status(OrderStatus.PENDING)
                .totalAmount(10000)
                .shippingAddress("서울시 강남구")
                .build();

        return Payment.builder()
                .order(order)
                .amount(10000)
                .status(PaymentStatus.PROCESSING)
                .gatewayPaymentKey(tid)
                .build();
    }

    @Test
    void charge_성공시_PaymentGatewayResult_success를_반환한다() {
        // Arrange
        Payment payment = buildPayment("nicepay_tid_123");
        NicePayApproveResponse response = new NicePayApproveResponse();
        ReflectionTestUtils.setField(response, "resultCode", "0000");
        ReflectionTestUtils.setField(response, "tid", "nicepay_tid_123");
        given(nicePayClient.approve(eq("nicepay_tid_123"), any())).willReturn(response);

        // Act
        PaymentGatewayResult result = adapter.charge(payment);

        // Assert
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getGatewayTransactionId()).isEqualTo("nicepay_tid_123");
    }

    @Test
    void charge_실패시_PaymentGatewayResult_failure를_반환한다() {
        // Arrange
        Payment payment = buildPayment("nicepay_tid_123");
        given(nicePayClient.approve(eq("nicepay_tid_123"), any()))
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
        Payment payment = buildPayment("nicepay_tid_123");
        given(nicePayClient.approve(eq("nicepay_tid_123"), any()))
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
        Payment payment = buildPayment("nicepay_tid_123");
        NicePayCancelResponse response = new NicePayCancelResponse();
        ReflectionTestUtils.setField(response, "resultCode", "0000");
        ReflectionTestUtils.setField(response, "tid", "nicepay_tid_123");
        given(nicePayClient.cancel(eq("nicepay_tid_123"), any())).willReturn(response);

        // Act
        PaymentGatewayResult result = adapter.cancel(payment);

        // Assert
        assertThat(result.isSuccess()).isTrue();
    }

    @Test
    void cancel_실패시_PaymentGatewayResult_failure를_반환한다() {
        // Arrange
        Payment payment = buildPayment("nicepay_tid_123");
        given(nicePayClient.cancel(eq("nicepay_tid_123"), any()))
                .willThrow(new BusinessException(ErrorCode.PAYMENT_GATEWAY_ERROR));

        // Act
        PaymentGatewayResult result = adapter.cancel(payment);

        // Assert
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(ErrorCode.PAYMENT_GATEWAY_ERROR.name());
    }

    @Test
    void cancel_네트워크오류시_GATEWAY_UNAVAILABLE_failure를_반환한다() {
        // Arrange
        Payment payment = buildPayment("nicepay_tid_123");
        given(nicePayClient.cancel(eq("nicepay_tid_123"), any()))
                .willThrow(new RuntimeException("Connection refused"));

        // Act
        PaymentGatewayResult result = adapter.cancel(payment);

        // Assert
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(GatewayConstants.GATEWAY_UNAVAILABLE);
    }

    @Test
    void supports_NICE이면_true를_반환한다() {
        assertThat(adapter.supports(PaymentGatewayProvider.NICE)).isTrue();
    }

    @Test
    void supports_NICE가_아니면_false를_반환한다() {
        assertThat(adapter.supports(PaymentGatewayProvider.TOSS)).isFalse();
    }
}
