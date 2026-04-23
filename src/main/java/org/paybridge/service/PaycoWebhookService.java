package org.paybridge.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.paybridge.domain.Payment;
import org.paybridge.domain.constant.PaymentStatus;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.gateway.payco.dto.PaycoWebhookPayload;
import org.paybridge.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaycoWebhookService {

    private final PaymentRepository paymentRepository;
    private final OrderService orderService;

    @Transactional
    public void handle(PaycoWebhookPayload payload) {
        Long orderId;
        try {
            orderId = Long.parseLong(payload.getOrderNo());
        } catch (NumberFormatException e) {
            log.warn("Webhook from PAYCO ignored: invalid orderId value={}", payload.getOrderNo());
            return;
        }

        String status = payload.getStatus();
        log.info("Webhook received from PAYCO orderId={} status={}", orderId, status);

        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PAYMENT_NOT_FOUND));

        switch (status) {
            case PaycoWebhookPayload.STATUS_PAYMENT_COMPLETE -> {
                if (payment.getStatus() != PaymentStatus.COMPLETED) {
                    payment.complete();
                    orderService.confirm(orderId);
                    log.info("Payment completed from PAYCO orderId={}", orderId);
                } else {
                    log.warn("Webhook from PAYCO ignored: payment already completed orderId={}", orderId);
                }
            }
            case PaycoWebhookPayload.STATUS_PAYMENT_CANCEL -> {
                if (payment.getStatus() != PaymentStatus.CANCELLED) {
                    payment.cancel();
                    orderService.cancel(orderId);
                    log.info("Payment cancelled from PAYCO orderId={}", orderId);
                } else {
                    log.warn("Webhook from PAYCO ignored: payment already cancelled orderId={}", orderId);
                }
            }
            default -> log.warn("Webhook from PAYCO ignored: unknown status={} orderId={}", status, orderId);
        }
    }
}
