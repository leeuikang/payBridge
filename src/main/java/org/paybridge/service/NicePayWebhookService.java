package org.paybridge.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.paybridge.domain.Payment;
import org.paybridge.domain.constant.PaymentStatus;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.gateway.nice.dto.NicePayWebhookPayload;
import org.paybridge.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PAYMENT_NOT_FOUND));

        switch (status) {
            case NicePayWebhookPayload.STATUS_PAID -> {
                if (payment.getStatus() != PaymentStatus.COMPLETED) {
                    payment.complete();
                    orderService.confirm(orderId);
                    log.info("Payment completed from NICE orderId={}", orderId);
                } else {
                    log.warn("Webhook from NICE ignored: payment already completed orderId={}", orderId);
                }
            }
            case NicePayWebhookPayload.STATUS_CANCELLED -> {
                if (payment.getStatus() != PaymentStatus.CANCELLED) {
                    payment.cancel();
                    orderService.cancel(orderId);
                    log.info("Payment cancelled from NICE orderId={}", orderId);
                } else {
                    log.warn("Webhook from NICE ignored: payment already cancelled orderId={}", orderId);
                }
            }
            default -> log.warn("Webhook from NICE ignored: unknown status={} orderId={}", status, orderId);
        }
    }
}
