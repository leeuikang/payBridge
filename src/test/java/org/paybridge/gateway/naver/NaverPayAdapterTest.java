package org.paybridge.gateway.naver;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.paybridge.domain.Order;
import org.paybridge.domain.Payment;
import org.paybridge.domain.PaymentMethod;
import org.paybridge.domain.User;
import org.paybridge.domain.constant.OrderStatus;
import org.paybridge.domain.constant.PaymentGatewayProvider;
import org.paybridge.domain.constant.PaymentMethodType;
import org.paybridge.domain.constant.PaymentStatus;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.gateway.GatewayConstants;
import org.paybridge.gateway.PaymentGatewayResult;
import org.paybridge.gateway.naver.dto.NaverPayApproveResponse;
import org.paybridge.gateway.naver.dto.NaverPayCancelResponse;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class NaverPayAdapterTest {

    @Mock
    private NaverPayClient naverPayClient;

    @InjectMocks
    private NaverPayAdapter adapter;

    private Payment buildPayment(String paymentId) {
        User user = User.builder().build();
        ReflectionTestUtils.setField(user, "id", 1L);

        PaymentMethod paymentMethod = PaymentMethod.builder()
                .user(user)
                .type(PaymentMethodType.CARD)
                .gatewayProvider(PaymentGatewayProvider.NAVER)
                .maskedNumber("************1234")
                .isDefault(true)
                .build();

        Order order = Order.builder()
                .status(OrderStatus.PENDING)
                .totalAmount(10000)
                .shippingAddress("서울시 강남구")
                .build();
        ReflectionTestUtils.setField(order, "id", 1L);

        return Payment.builder()
                .order(order)
                .paymentMethod(paymentMethod)
                .amount(10000)
                .status(PaymentStatus.PROCESSING)
                .gatewayPaymentKey(paymentId)
                .build();
    }

    private NaverPayApproveResponse buildApproveResponse(String payHistId) {
        NaverPayApproveResponse response = new NaverPayApproveResponse();
        NaverPayApproveResponse.Body body = new NaverPayApproveResponse.Body();
        NaverPayApproveResponse.Detail detail = new NaverPayApproveResponse.Detail();
        ReflectionTestUtils.setField(detail, "payHistId", payHistId);
        ReflectionTestUtils.setField(body, "detail", detail);
        ReflectionTestUtils.setField(response, "code", "Success");
        ReflectionTestUtils.setField(response, "body", body);
        return response;
    }

    private NaverPayCancelResponse buildCancelResponse(String cancelHistId) {
        NaverPayCancelResponse response = new NaverPayCancelResponse();
        NaverPayCancelResponse.Body body = new NaverPayCancelResponse.Body();
        ReflectionTestUtils.setField(body, "cancelHistId", cancelHistId);
        ReflectionTestUtils.setField(response, "code", "Success");
        ReflectionTestUtils.setField(response, "body", body);
        return response;
    }

    @Test
    void charge_성공시_PaymentGatewayResult_success를_반환한다() {
        // Arrange
        Payment payment = buildPayment("naver_payment_id_123");
        given(naverPayClient.approve(any())).willReturn(buildApproveResponse("pay_hist_id_abc"));

        // Act
        PaymentGatewayResult result = adapter.charge(payment);

        // Assert
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getGatewayTransactionId()).isEqualTo("pay_hist_id_abc");
        // cancel()은 승인 때 쓴 원본 paymentId를 그대로 요구하므로 canonical 거래ID(payHistId)와 달라야 한다.
        assertThat(result.getCancelReferenceId()).isEqualTo("naver_payment_id_123");
    }

    @Test
    void charge_실패시_PaymentGatewayResult_failure를_반환한다() {
        // Arrange
        Payment payment = buildPayment("naver_payment_id_123");
        given(naverPayClient.approve(any()))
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
        Payment payment = buildPayment("naver_payment_id_123");
        given(naverPayClient.approve(any())).willThrow(new RuntimeException("Connection refused"));

        // Act
        PaymentGatewayResult result = adapter.charge(payment);

        // Assert
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(GatewayConstants.GATEWAY_UNAVAILABLE);
    }

    @Test
    void cancel_성공시_PaymentGatewayResult_success를_반환한다() {
        // Arrange
        Payment payment = buildPayment("naver_payment_id_123");
        given(naverPayClient.cancel(any())).willReturn(buildCancelResponse("cancel_hist_id_xyz"));

        // Act
        PaymentGatewayResult result = adapter.cancel(payment);

        // Assert
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getGatewayTransactionId()).isEqualTo("cancel_hist_id_xyz");
    }

    @Test
    void cancel_실패시_PaymentGatewayResult_failure를_반환한다() {
        // Arrange
        Payment payment = buildPayment("naver_payment_id_123");
        given(naverPayClient.cancel(any()))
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
        Payment payment = buildPayment("naver_payment_id_123");
        given(naverPayClient.cancel(any())).willThrow(new RuntimeException("Connection refused"));

        // Act
        PaymentGatewayResult result = adapter.cancel(payment);

        // Assert
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(GatewayConstants.GATEWAY_UNAVAILABLE);
    }

    @Test
    void supports_NAVER이면_true를_반환한다() {
        assertThat(adapter.supports(PaymentGatewayProvider.NAVER)).isTrue();
    }

    @Test
    void supports_NAVER가_아니면_false를_반환한다() {
        assertThat(adapter.supports(PaymentGatewayProvider.TOSS)).isFalse();
    }
}
