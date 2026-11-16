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
import org.paybridge.gateway.nice.dto.NicePayWebhookPayload;
import org.paybridge.repository.PaymentRepository;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class NicePayWebhookServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private OrderService orderService;

    @InjectMocks
    private NicePayWebhookService nicePayWebhookService;

    private NicePayWebhookPayload buildPayload(String resultCode, String status, String orderId) {
        NicePayWebhookPayload payload = new NicePayWebhookPayload();
        ReflectionTestUtils.setField(payload, "resultCode", resultCode);
        ReflectionTestUtils.setField(payload, "status", status);
        ReflectionTestUtils.setField(payload, "orderId", orderId);
        ReflectionTestUtils.setField(payload, "tid", "nicepay_tid_123");
        ReflectionTestUtils.setField(payload, "amount", 10000);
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
    void handle_paid이면_결제가_완료되고_주문이_확인된다() {
        // Arrange
        NicePayWebhookPayload payload = buildPayload(
                NicePayWebhookPayload.RESULT_CODE_SUCCESS,
                NicePayWebhookPayload.STATUS_PAID,
                "1");
        Payment payment = buildPayment(PaymentStatus.PROCESSING);
        given(paymentRepository.findByOrderId(1L)).willReturn(Optional.of(payment));

        // Act
        nicePayWebhookService.handle(payload);

        // Assert
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
        then(orderService).should().confirmIfNotCancelled(1L);
    }

    @Test
    void handle_cancelled이면_결제가_취소되고_주문이_취소된다() {
        // Arrange
        NicePayWebhookPayload payload = buildPayload(
                NicePayWebhookPayload.RESULT_CODE_SUCCESS,
                NicePayWebhookPayload.STATUS_CANCELLED,
                "1");
        Payment payment = buildPayment(PaymentStatus.PROCESSING);
        given(paymentRepository.findByOrderId(1L)).willReturn(Optional.of(payment));

        // Act
        nicePayWebhookService.handle(payload);

        // Assert
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.CANCELLED);
        then(orderService).should().cancelIfNotCancelled(1L);
    }

    @Test
    void handle_실패_resultCode이면_무시된다() {
        // Arrange
        NicePayWebhookPayload payload = buildPayload("9999", NicePayWebhookPayload.STATUS_PAID, "1");

        // Act
        nicePayWebhookService.handle(payload);

        // Assert
        then(paymentRepository).should(never()).findByOrderId(anyLong());
    }

    @Test
    void handle_비정상_orderId이면_무시된다() {
        // Arrange
        NicePayWebhookPayload payload = buildPayload(
                NicePayWebhookPayload.RESULT_CODE_SUCCESS,
                NicePayWebhookPayload.STATUS_PAID,
                "not-a-number");

        // Act
        nicePayWebhookService.handle(payload);

        // Assert
        then(paymentRepository).should(never()).findByOrderId(anyLong());
    }

    @Test
    void handle_미지원_상태는_무시된다() {
        // Arrange
        NicePayWebhookPayload payload = buildPayload(
                NicePayWebhookPayload.RESULT_CODE_SUCCESS,
                "ready",
                "1");
        Payment payment = buildPayment(PaymentStatus.PROCESSING);
        given(paymentRepository.findByOrderId(1L)).willReturn(Optional.of(payment));

        // Act
        nicePayWebhookService.handle(payload);

        // Assert
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PROCESSING);
        then(orderService).should(never()).confirmIfNotCancelled(anyLong());
        then(orderService).should(never()).cancelIfNotCancelled(anyLong());
    }

    @Test
    void handle_결제_정보가_없으면_예외없이_무시된다() {
        // Arrange — 우리 시스템에 없는 주문은 재시도해도 결과가 같으므로 200으로 응답해야 한다
        NicePayWebhookPayload payload = buildPayload(
                NicePayWebhookPayload.RESULT_CODE_SUCCESS,
                NicePayWebhookPayload.STATUS_PAID,
                "999");
        given(paymentRepository.findByOrderId(999L)).willReturn(Optional.empty());

        // Act & Assert
        assertThatCode(() -> nicePayWebhookService.handle(payload)).doesNotThrowAnyException();
        then(orderService).should(never()).confirmIfNotCancelled(anyLong());
    }

    @Test
    void handle_금액이_일치하지_않으면_완료_처리하지_않는다() {
        // Arrange
        NicePayWebhookPayload payload = buildPayload(
                NicePayWebhookPayload.RESULT_CODE_SUCCESS,
                NicePayWebhookPayload.STATUS_PAID,
                "1");
        ReflectionTestUtils.setField(payload, "amount", 999);
        Payment payment = buildPayment(PaymentStatus.PROCESSING);
        given(paymentRepository.findByOrderId(1L)).willReturn(Optional.of(payment));

        // Act
        nicePayWebhookService.handle(payload);

        // Assert
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PROCESSING);
        then(orderService).should(never()).confirmIfNotCancelled(anyLong());
    }

    @Test
    void handle_이미_완료된_결제는_중복_처리하지_않는다() {
        // Arrange
        NicePayWebhookPayload payload = buildPayload(
                NicePayWebhookPayload.RESULT_CODE_SUCCESS,
                NicePayWebhookPayload.STATUS_PAID,
                "1");
        Payment payment = buildPayment(PaymentStatus.COMPLETED);
        given(paymentRepository.findByOrderId(1L)).willReturn(Optional.of(payment));

        // Act
        nicePayWebhookService.handle(payload);

        // Assert
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
        then(orderService).should(never()).confirmIfNotCancelled(anyLong());
    }
}
