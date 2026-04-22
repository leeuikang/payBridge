package org.paybridge.gateway.kakao;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.paybridge.domain.Order;
import org.paybridge.domain.Payment;
import org.paybridge.domain.PaymentMethod;
import org.paybridge.gateway.GatewayConstants;
import org.paybridge.domain.User;
import org.paybridge.domain.constant.OrderStatus;
import org.paybridge.domain.constant.PaymentGatewayProvider;
import org.paybridge.domain.constant.PaymentMethodType;
import org.paybridge.domain.constant.PaymentStatus;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.gateway.PaymentGatewayResult;
import org.paybridge.gateway.kakao.dto.KakaoCancelResponse;
import org.paybridge.gateway.kakao.dto.KakaoPayApproveResponse;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class KakaoPayAdapterTest {

    @Mock
    private KakaoPayClient kakaoPayClient;

    @InjectMocks
    private KakaoPayAdapter adapter;

    private Payment buildPayment(String gatewayPaymentKey) {
        User user = User.builder().build();
        ReflectionTestUtils.setField(user, "id", 1L);

        PaymentMethod paymentMethod = PaymentMethod.builder()
                .user(user)
                .type(PaymentMethodType.CARD)
                .gatewayProvider(PaymentGatewayProvider.KAKAO)
                .maskedNumber("************1234")
                .isDefault(true)
                .build();

        Order order = Order.builder()
                .status(OrderStatus.PENDING)
                .totalAmount(10000)
                .shippingAddress("서울시 강남구")
                .build();

        return Payment.builder()
                .order(order)
                .paymentMethod(paymentMethod)
                .amount(10000)
                .status(PaymentStatus.PROCESSING)
                .gatewayPaymentKey(gatewayPaymentKey)
                .build();
    }

    @Test
    void charge_성공시_PaymentGatewayResult_success를_반환한다() {
        // Arrange
        Payment payment = buildPayment("T1234567890:pg_token_abc");
        KakaoPayApproveResponse response = new KakaoPayApproveResponse();
        ReflectionTestUtils.setField(response, "tid", "T1234567890");
        given(kakaoPayClient.approve(any())).willReturn(response);

        // Act
        PaymentGatewayResult result = adapter.charge(payment);

        // Assert
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getGatewayTransactionId()).isEqualTo("T1234567890");
    }

    @Test
    void charge_실패시_PaymentGatewayResult_failure를_반환한다() {
        // Arrange
        Payment payment = buildPayment("T1234567890:pg_token_abc");
        given(kakaoPayClient.approve(any()))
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
        Payment payment = buildPayment("T1234567890:pg_token_abc");
        given(kakaoPayClient.approve(any())).willThrow(new RuntimeException("Connection refused"));

        // Act
        PaymentGatewayResult result = adapter.charge(payment);

        // Assert
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(GatewayConstants.GATEWAY_UNAVAILABLE);
    }

    @Test
    void charge_잘못된_gatewayPaymentKey_형식이면_failure를_반환한다() {
        // Arrange
        Payment payment = buildPayment("invalid-key-without-colon");

        // Act
        PaymentGatewayResult result = adapter.charge(payment);

        // Assert
        assertThat(result.isSuccess()).isFalse();
    }

    @Test
    void cancel_성공시_PaymentGatewayResult_success를_반환한다() {
        // Arrange
        Payment payment = buildPayment("T1234567890:pg_token_abc");
        KakaoCancelResponse response = new KakaoCancelResponse();
        ReflectionTestUtils.setField(response, "tid", "T1234567890");
        given(kakaoPayClient.cancel(any())).willReturn(response);

        // Act
        PaymentGatewayResult result = adapter.cancel(payment);

        // Assert
        assertThat(result.isSuccess()).isTrue();
    }

    @Test
    void cancel_실패시_PaymentGatewayResult_failure를_반환한다() {
        // Arrange
        Payment payment = buildPayment("T1234567890:pg_token_abc");
        given(kakaoPayClient.cancel(any()))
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
        Payment payment = buildPayment("T1234567890:pg_token_abc");
        given(kakaoPayClient.cancel(any())).willThrow(new RuntimeException("Connection refused"));

        // Act
        PaymentGatewayResult result = adapter.cancel(payment);

        // Assert
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(GatewayConstants.GATEWAY_UNAVAILABLE);
    }

    @Test
    void supports_KAKAO이면_true를_반환한다() {
        assertThat(adapter.supports(PaymentGatewayProvider.KAKAO)).isTrue();
    }

    @Test
    void supports_KAKAO가_아니면_false를_반환한다() {
        assertThat(adapter.supports(PaymentGatewayProvider.TOSS)).isFalse();
    }
}
