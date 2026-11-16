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
import org.paybridge.gateway.payco.dto.PaycoWebhookPayload;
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
class PaycoWebhookServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private OrderService orderService;

    @InjectMocks
    private PaycoWebhookService paycoWebhookService;

    private PaycoWebhookPayload buildPayload(String status, String orderNo) {
        PaycoWebhookPayload payload = new PaycoWebhookPayload();
        ReflectionTestUtils.setField(payload, "status", status);
        ReflectionTestUtils.setField(payload, "orderNo", orderNo);
        ReflectionTestUtils.setField(payload, "paySeqNo", "pay_seq_no_abc");
        ReflectionTestUtils.setField(payload, "totalAmt", 10000);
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
    void handle_PAYMENT_COMPLETE이면_결제가_완료되고_주문이_확인된다() {
        // Arrange
        PaycoWebhookPayload payload = buildPayload(PaycoWebhookPayload.STATUS_PAYMENT_COMPLETE, "1");
        Payment payment = buildPayment(PaymentStatus.PROCESSING);
        given(paymentRepository.findByOrderId(1L)).willReturn(Optional.of(payment));

        // Act
        paycoWebhookService.handle(payload);

        // Assert
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
        then(orderService).should().confirmIfNotCancelled(1L);
    }

    @Test
    void handle_PAYMENT_CANCEL이면_결제가_취소되고_주문이_취소된다() {
        // Arrange
        PaycoWebhookPayload payload = buildPayload(PaycoWebhookPayload.STATUS_PAYMENT_CANCEL, "1");
        Payment payment = buildPayment(PaymentStatus.PROCESSING);
        given(paymentRepository.findByOrderId(1L)).willReturn(Optional.of(payment));

        // Act
        paycoWebhookService.handle(payload);

        // Assert
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.CANCELLED);
        then(orderService).should().cancelIfNotCancelled(1L);
    }

    @Test
    void handle_비정상_orderNo이면_무시된다() {
        // Arrange
        PaycoWebhookPayload payload = buildPayload(PaycoWebhookPayload.STATUS_PAYMENT_COMPLETE, "not-a-number");

        // Act
        paycoWebhookService.handle(payload);

        // Assert
        then(paymentRepository).should(never()).findByOrderId(anyLong());
    }

    @Test
    void handle_미지원_상태는_무시된다() {
        // Arrange
        PaycoWebhookPayload payload = buildPayload("UNKNOWN_STATUS", "1");
        Payment payment = buildPayment(PaymentStatus.PROCESSING);
        given(paymentRepository.findByOrderId(1L)).willReturn(Optional.of(payment));

        // Act
        paycoWebhookService.handle(payload);

        // Assert
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PROCESSING);
        then(orderService).should(never()).confirmIfNotCancelled(anyLong());
        then(orderService).should(never()).cancelIfNotCancelled(anyLong());
    }

    @Test
    void handle_결제_정보가_없으면_예외없이_무시된다() {
        // Arrange — 우리 시스템에 없는 주문은 재시도해도 결과가 같으므로 200으로 응답해야 한다
        PaycoWebhookPayload payload = buildPayload(PaycoWebhookPayload.STATUS_PAYMENT_COMPLETE, "999");
        given(paymentRepository.findByOrderId(999L)).willReturn(Optional.empty());

        // Act & Assert
        assertThatCode(() -> paycoWebhookService.handle(payload)).doesNotThrowAnyException();
        then(orderService).should(never()).confirmIfNotCancelled(anyLong());
    }

    @Test
    void handle_금액이_일치하지_않으면_완료_처리하지_않는다() {
        // Arrange
        PaycoWebhookPayload payload = buildPayload(PaycoWebhookPayload.STATUS_PAYMENT_COMPLETE, "1");
        ReflectionTestUtils.setField(payload, "totalAmt", 999);
        Payment payment = buildPayment(PaymentStatus.PROCESSING);
        given(paymentRepository.findByOrderId(1L)).willReturn(Optional.of(payment));

        // Act
        paycoWebhookService.handle(payload);

        // Assert
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PROCESSING);
        then(orderService).should(never()).confirmIfNotCancelled(anyLong());
    }

    @Test
    void handle_이미_완료된_결제는_중복_처리하지_않는다() {
        // Arrange
        PaycoWebhookPayload payload = buildPayload(PaycoWebhookPayload.STATUS_PAYMENT_COMPLETE, "1");
        Payment payment = buildPayment(PaymentStatus.COMPLETED);
        given(paymentRepository.findByOrderId(1L)).willReturn(Optional.of(payment));

        // Act
        paycoWebhookService.handle(payload);

        // Assert
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
        then(orderService).should(never()).confirmIfNotCancelled(anyLong());
    }

    @Test
    void handle_이미_취소된_결제는_중복_처리하지_않는다() {
        // Arrange
        PaycoWebhookPayload payload = buildPayload(PaycoWebhookPayload.STATUS_PAYMENT_CANCEL, "1");
        Payment payment = buildPayment(PaymentStatus.CANCELLED);
        given(paymentRepository.findByOrderId(1L)).willReturn(Optional.of(payment));

        // Act
        paycoWebhookService.handle(payload);

        // Assert
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.CANCELLED);
        then(orderService).should(never()).cancelIfNotCancelled(anyLong());
    }
}
