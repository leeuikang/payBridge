package org.paybridge.gateway.payco;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.paybridge.domain.Order;
import org.paybridge.domain.Payment;
import org.paybridge.domain.constant.OrderStatus;
import org.paybridge.domain.constant.PaymentGatewayProvider;
import org.paybridge.domain.constant.PaymentStatus;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.gateway.GatewayConstants;
import org.paybridge.gateway.PaymentGatewayResult;
import org.paybridge.gateway.payco.dto.PaycoApproveResponse;
import org.paybridge.gateway.payco.dto.PaycoCancelResponse;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class PaycoAdapterTest {

    @Mock
    private PaycoClient paycoClient;

    @InjectMocks
    private PaycoAdapter adapter;

    private Payment buildPayment(String orderNo) {
        Order order = Order.builder()
                .status(OrderStatus.PENDING)
                .totalAmount(10000)
                .shippingAddress("서울시 강남구")
                .build();

        return Payment.builder()
                .order(order)
                .amount(10000)
                .status(PaymentStatus.PROCESSING)
                .gatewayPaymentKey(orderNo)
                .build();
    }

    private PaycoApproveResponse buildApproveResponse(String paySeqNo) {
        PaycoApproveResponse response = new PaycoApproveResponse();
        PaycoApproveResponse.PaymentDetails details = new PaycoApproveResponse.PaymentDetails();
        ReflectionTestUtils.setField(details, "paySeqNo", paySeqNo);
        ReflectionTestUtils.setField(response, "code", "S00000");
        ReflectionTestUtils.setField(response, "paymentDetails", details);
        return response;
    }

    private PaycoCancelResponse buildCancelResponse(String cancelSeqNo) {
        PaycoCancelResponse response = new PaycoCancelResponse();
        PaycoCancelResponse.PaymentDetails details = new PaycoCancelResponse.PaymentDetails();
        ReflectionTestUtils.setField(details, "cancelSeqNo", cancelSeqNo);
        ReflectionTestUtils.setField(response, "code", "S00000");
        ReflectionTestUtils.setField(response, "paymentDetails", details);
        return response;
    }

    @Test
    void charge_성공시_PaymentGatewayResult_success를_반환한다() {
        // Arrange
        Payment payment = buildPayment("payco_order_no_123");
        given(paycoClient.approve(any())).willReturn(buildApproveResponse("pay_seq_no_abc"));

        // Act
        PaymentGatewayResult result = adapter.charge(payment);

        // Assert
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getGatewayTransactionId()).isEqualTo("pay_seq_no_abc");
        // cancel()은 승인 때 쓴 원본 orderNo를 그대로 요구하므로 canonical 거래ID(paySeqNo)와 달라야 한다.
        assertThat(result.getCancelReferenceId()).isEqualTo("payco_order_no_123");
    }

    @Test
    void charge_실패시_PaymentGatewayResult_failure를_반환한다() {
        // Arrange
        Payment payment = buildPayment("payco_order_no_123");
        given(paycoClient.approve(any()))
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
        Payment payment = buildPayment("payco_order_no_123");
        given(paycoClient.approve(any())).willThrow(new RuntimeException("Connection refused"));

        // Act
        PaymentGatewayResult result = adapter.charge(payment);

        // Assert
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(GatewayConstants.GATEWAY_UNAVAILABLE);
    }

    @Test
    void cancel_성공시_PaymentGatewayResult_success를_반환한다() {
        // Arrange
        Payment payment = buildPayment("payco_order_no_123");
        given(paycoClient.cancel(any())).willReturn(buildCancelResponse("cancel_seq_no_xyz"));

        // Act
        PaymentGatewayResult result = adapter.cancel(payment);

        // Assert
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getGatewayTransactionId()).isEqualTo("cancel_seq_no_xyz");
    }

    @Test
    void cancel_실패시_PaymentGatewayResult_failure를_반환한다() {
        // Arrange
        Payment payment = buildPayment("payco_order_no_123");
        given(paycoClient.cancel(any()))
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
        Payment payment = buildPayment("payco_order_no_123");
        given(paycoClient.cancel(any())).willThrow(new RuntimeException("Connection refused"));

        // Act
        PaymentGatewayResult result = adapter.cancel(payment);

        // Assert
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(GatewayConstants.GATEWAY_UNAVAILABLE);
    }

    @Test
    void supports_PAYCO이면_true를_반환한다() {
        assertThat(adapter.supports(PaymentGatewayProvider.PAYCO)).isTrue();
    }

    @Test
    void supports_PAYCO가_아니면_false를_반환한다() {
        assertThat(adapter.supports(PaymentGatewayProvider.TOSS)).isFalse();
    }
}
