package org.paybridge.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.paybridge.domain.Order;
import org.paybridge.domain.Payment;
import org.paybridge.domain.constant.OrderStatus;
import org.paybridge.domain.constant.PaymentStatus;
import org.paybridge.gateway.kakao.dto.KakaoPayWebhookPayload;
import org.paybridge.repository.PaymentRepository;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class KakaoPayWebhookServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private OrderService orderService;

    @InjectMocks
    private KakaoPayWebhookService kakaoPayWebhookService;

    private KakaoPayWebhookPayload buildPayload(String status, String orderId) {
        KakaoPayWebhookPayload payload = new KakaoPayWebhookPayload();
        ReflectionTestUtils.setField(payload, "tid", "T1234567890");
        ReflectionTestUtils.setField(payload, "status", status);
        ReflectionTestUtils.setField(payload, "partnerOrderId", orderId);
        return payload;
    }

    private Payment buildPayment(PaymentStatus status) {
        Order order = Order.builder()
                .status(OrderStatus.PENDING)
                .totalAmount(10000)
                .shippingAddress("서울시 강남구")
                .build();
        return Payment.builder()
                .order(order)
                .amount(10000)
                .status(status)
                .build();
    }

    @Test
    void handle_SUCCESS_PAYMENT이면_결제가_완료되고_주문이_확인된다() {
        // Arrange
        KakaoPayWebhookPayload payload = buildPayload(
                KakaoPayWebhookPayload.STATUS_SUCCESS_PAYMENT, "1");
        Payment payment = buildPayment(PaymentStatus.PROCESSING);
        given(paymentRepository.findByOrderId(1L)).willReturn(Optional.of(payment));

        // Act
        kakaoPayWebhookService.handle(payload);

        // Assert
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
        then(orderService).should().confirmIfNotCancelled(1L);
    }

    @Test
    void handle_CANCEL_PAYMENT이면_결제가_취소되고_주문이_취소된다() {
        // Arrange
        KakaoPayWebhookPayload payload = buildPayload(
                KakaoPayWebhookPayload.STATUS_CANCEL_PAYMENT, "1");
        Payment payment = buildPayment(PaymentStatus.PROCESSING);
        given(paymentRepository.findByOrderId(1L)).willReturn(Optional.of(payment));

        // Act
        kakaoPayWebhookService.handle(payload);

        // Assert
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.CANCELLED);
        then(orderService).should().cancelIfNotCancelled(1L);
    }

    @Test
    void handle_미지원_상태는_무시된다() {
        // Arrange
        KakaoPayWebhookPayload payload = buildPayload("READY", "1");
        Payment payment = buildPayment(PaymentStatus.PROCESSING);
        given(paymentRepository.findByOrderId(1L)).willReturn(Optional.of(payment));

        // Act
        kakaoPayWebhookService.handle(payload);

        // Assert
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PROCESSING);
        then(orderService).should(never()).confirmIfNotCancelled(anyLong());
        then(orderService).should(never()).cancelIfNotCancelled(anyLong());
    }

    @Test
    void handle_이미_완료된_결제는_중복_처리하지_않는다() {
        // Arrange
        KakaoPayWebhookPayload payload = buildPayload(
                KakaoPayWebhookPayload.STATUS_SUCCESS_PAYMENT, "1");
        Payment payment = buildPayment(PaymentStatus.COMPLETED);
        given(paymentRepository.findByOrderId(1L)).willReturn(Optional.of(payment));

        // Act
        kakaoPayWebhookService.handle(payload);

        // Assert
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
        then(orderService).should(never()).confirmIfNotCancelled(anyLong());
    }
}
