package org.paybridge.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.paybridge.domain.Payment;
import org.paybridge.domain.constant.PaymentStatus;
import org.paybridge.gateway.nice.dto.NicePayWebhookPayload;
import org.paybridge.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class NicePayWebhookService {

    private final PaymentRepository paymentRepository;
    private final OrderService orderService;

    @Transactional
    public void handle(NicePayWebhookPayload payload) {
        if (!NicePayWebhookPayload.RESULT_CODE_SUCCESS.equals(payload.getResultCode())) {
            log.warn("Webhook from NICE ignored: non-success resultCode={} resultMsg={}", payload.getResultCode(), payload.getResultMsg());
            return;
        }

        Long orderId;
        try {
            orderId = Long.parseLong(payload.getOrderId());
        } catch (NumberFormatException e) {
            log.warn("Webhook from NICE ignored: invalid orderId value={}", payload.getOrderId());
            return;
        }

        String status = payload.getStatus();
        log.info("Webhook received from NICE orderId={} status={}", orderId, status);

        // 우리 시스템에 없는 주문은 재시도해도 결과가 달라지지 않으므로 200으로 응답해 PG 재시도를 막는다
        Optional<Payment> found = paymentRepository.findByOrderId(orderId);
        if (found.isEmpty()) {
            log.warn("Webhook from NICE ignored: payment not found orderId={}", orderId);
            return;
        }
        Payment payment = found.get();

        switch (status) {
            case NicePayWebhookPayload.STATUS_PAID -> {
                // 완료 처리 전 금액 대조 — 서명 검증이 생략되는 환경에서의 마지막 방어선
                if (payload.getAmount() != payment.getAmount()) {
                    log.warn("Webhook from NICE ignored: amount mismatch orderId={} expected={} actual={}",
                            orderId, payment.getAmount(), payload.getAmount());
                    return;
                }
                if (payment.getStatus() != PaymentStatus.COMPLETED) {
                    payment.complete();
                    orderService.confirmIfNotCancelled(orderId);
                    log.info("Payment completed from NICE orderId={}", orderId);
                } else {
                    log.warn("Webhook from NICE ignored: payment already completed orderId={}", orderId);
                }
            }
            case NicePayWebhookPayload.STATUS_CANCELLED -> {
                if (payment.getStatus() != PaymentStatus.CANCELLED) {
                    payment.cancel();
                    orderService.cancelIfNotCancelled(orderId);
                    log.info("Payment cancelled from NICE orderId={}", orderId);
                } else {
                    log.warn("Webhook from NICE ignored: payment already cancelled orderId={}", orderId);
                }
            }
            default -> log.warn("Webhook from NICE ignored: unknown status={} orderId={}", status, orderId);
        }
    }
}
