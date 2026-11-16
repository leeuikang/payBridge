package org.paybridge.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.paybridge.domain.Payment;
import org.paybridge.domain.constant.PaymentStatus;
import org.paybridge.gateway.toss.dto.TossWebhookPayload;
import org.paybridge.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class TossWebhookService {

    private final PaymentRepository paymentRepository;
    private final OrderService orderService;

    @Transactional
    public void handle(TossWebhookPayload payload) {
        if (!TossWebhookPayload.EVENT_PAYMENT_STATUS_CHANGED.equals(payload.getEventType())) {
            log.warn("Webhook from TOSS ignored: unknown eventType={}", payload.getEventType());
            return;
        }

        // 다른 PG사는 orderId가 평평한 필드라 parseLong(null)이 NumberFormatException으로 걸러지지만,
        // TOSS는 중첩 구조(data.orderId)여서 data 누락 시 필드 접근 시점에 NPE가 된다
        if (payload.getData() == null) {
            log.warn("Webhook from TOSS ignored: data field missing");
            return;
        }

        Long orderId;
        try {
            orderId = Long.parseLong(payload.getData().getOrderId());
        } catch (NumberFormatException e) {
            log.warn("Webhook from TOSS ignored: invalid orderId value={}", payload.getData().getOrderId());
            return;
        }

        String status = payload.getData().getStatus();
        log.info("Webhook received from TOSS orderId={} status={}", orderId, status);

        // 우리 시스템에 없는 주문은 재시도해도 결과가 달라지지 않으므로 200으로 응답해 PG 재시도를 막는다
        Optional<Payment> found = paymentRepository.findByOrderId(orderId);
        if (found.isEmpty()) {
            log.warn("Webhook from TOSS ignored: payment not found orderId={}", orderId);
            return;
        }
        Payment payment = found.get();

        switch (status) {
            case TossWebhookPayload.STATUS_DONE -> {
                if (payment.getStatus() != PaymentStatus.COMPLETED) {
                    payment.complete();
                    orderService.confirmIfNotCancelled(orderId);
                    log.info("Payment completed from TOSS orderId={}", orderId);
                } else {
                    log.warn("Webhook from TOSS ignored: payment already completed orderId={}", orderId);
                }
            }
            case TossWebhookPayload.STATUS_CANCELED -> {
                if (payment.getStatus() != PaymentStatus.CANCELLED) {
                    payment.cancel();
                    orderService.cancelIfNotCancelled(orderId);
                    log.info("Payment cancelled from TOSS orderId={}", orderId);
                } else {
                    log.warn("Webhook from TOSS ignored: payment already cancelled orderId={}", orderId);
                }
            }
            default -> log.warn("Webhook from TOSS ignored: unknown status={} orderId={}", status, orderId);
        }
    }
}
