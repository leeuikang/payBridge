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
import org.paybridge.gateway.toss.dto.TossWebhookPayload;
import org.paybridge.repository.PaymentRepository;

import java.lang.reflect.Field;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class TossWebhookServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private OrderService orderService;

    @InjectMocks
    private TossWebhookService tossWebhookService;

    private TossWebhookPayload buildPayload(String eventType, String status, String orderId) throws Exception {
        TossWebhookPayload payload = new TossWebhookPayload();
        setField(payload, "eventType", eventType);
        setField(payload, "createdAt", "2026-04-22T10:00:00+09:00");

        TossWebhookPayload.TossWebhookData data = createData(status, orderId);
        setField(payload, "data", data);
        return payload;
    }

    private TossWebhookPayload.TossWebhookData createData(String status, String orderId) throws Exception {
        TossWebhookPayload.TossWebhookData data = new TossWebhookPayload.TossWebhookData();
        setField(data, "paymentKey", "toss_key_123");
        setField(data, "orderId", orderId);
        setField(data, "status", status);
        return data;
    }

    private void setField(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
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
    void handle_DONE이면_결제가_완료되고_주문이_확인된다() throws Exception {
        // Arrange
        TossWebhookPayload payload = buildPayload(
                TossWebhookPayload.EVENT_PAYMENT_STATUS_CHANGED,
                TossWebhookPayload.STATUS_DONE,
                "1");
        Payment payment = buildPayment(PaymentStatus.PROCESSING);
        given(paymentRepository.findByOrderId(1L)).willReturn(Optional.of(payment));

        // Act
        tossWebhookService.handle(payload);

        // Assert
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
        then(orderService).should().confirmIfNotCancelled(1L);
    }

    @Test
    void handle_CANCELED이면_결제가_취소되고_주문이_취소된다() throws Exception {
        // Arrange
        TossWebhookPayload payload = buildPayload(
                TossWebhookPayload.EVENT_PAYMENT_STATUS_CHANGED,
                TossWebhookPayload.STATUS_CANCELED,
                "1");
        Payment payment = buildPayment(PaymentStatus.PROCESSING);
        given(paymentRepository.findByOrderId(1L)).willReturn(Optional.of(payment));

        // Act
        tossWebhookService.handle(payload);

        // Assert
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.CANCELLED);
        then(orderService).should().cancelIfNotCancelled(1L);
    }

    @Test
    void handle_미지원_이벤트는_무시된다() throws Exception {
        // Arrange
        TossWebhookPayload payload = buildPayload("BILLING_KEY_ISSUED", "DONE", "1");

        // Act
        tossWebhookService.handle(payload);

        // Assert
        then(paymentRepository).should(never()).findByOrderId(anyLong());
    }

    @Test
    void handle_결제_정보가_없으면_예외없이_무시된다() throws Exception {
        // Arrange — 우리 시스템에 없는 주문은 재시도해도 결과가 같으므로 200으로 응답해야 한다
        TossWebhookPayload payload = buildPayload(
                TossWebhookPayload.EVENT_PAYMENT_STATUS_CHANGED,
                TossWebhookPayload.STATUS_DONE,
                "999");
        given(paymentRepository.findByOrderId(999L)).willReturn(Optional.empty());

        // Act & Assert
        assertThatCode(() -> tossWebhookService.handle(payload)).doesNotThrowAnyException();
        then(orderService).should(never()).confirmIfNotCancelled(anyLong());
    }

    @Test
    void handle_이미_완료된_결제는_중복_처리하지_않는다() throws Exception {
        // Arrange
        TossWebhookPayload payload = buildPayload(
                TossWebhookPayload.EVENT_PAYMENT_STATUS_CHANGED,
                TossWebhookPayload.STATUS_DONE,
                "1");
        Payment payment = buildPayment(PaymentStatus.COMPLETED);
        given(paymentRepository.findByOrderId(1L)).willReturn(Optional.of(payment));

        // Act
        tossWebhookService.handle(payload);

        // Assert
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
        then(orderService).should(never()).confirmIfNotCancelled(anyLong());
    }
}
