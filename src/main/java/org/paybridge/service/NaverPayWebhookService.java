package org.paybridge.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.paybridge.domain.Payment;
import org.paybridge.domain.constant.PaymentStatus;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.gateway.naver.dto.NaverPayWebhookPayload;
import org.paybridge.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class NaverPayWebhookService {

    private final PaymentRepository paymentRepository;
    private final OrderService orderService;

    @Transactional
    public void handle(NaverPayWebhookPayload payload) {
        Long orderId;
        try {
            orderId = Long.parseLong(payload.getMerchantPayKey());
        } catch (NumberFormatException e) {
            log.warn("Webhook from NAVER ignored: invalid orderId value={}", payload.getMerchantPayKey());
            return;
        }

        String status = payload.getStatus();
        log.info("Webhook received from NAVER orderId={} status={}", orderId, status);

        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PAYMENT_NOT_FOUND));

        switch (status) {
            case NaverPayWebhookPayload.STATUS_PAYMENT_COMPLETED -> {
                if (payment.getStatus() != PaymentStatus.COMPLETED) {
                    payment.complete();
                    orderService.confirm(orderId);
                    log.info("Payment completed from NAVER orderId={}", orderId);
                } else {
                    log.warn("Webhook from NAVER ignored: payment already completed orderId={}", orderId);
                }
            }
            case NaverPayWebhookPayload.STATUS_PAYMENT_CANCELLED -> {
                if (payment.getStatus() != PaymentStatus.CANCELLED) {
                    payment.cancel();
                    orderService.cancel(orderId);
                    log.info("Payment cancelled from NAVER orderId={}", orderId);
                } else {
                    log.warn("Webhook from NAVER ignored: payment already cancelled orderId={}", orderId);
                }
            }
            default -> log.warn("Webhook from NAVER ignored: unknown status={} orderId={}", status, orderId);
        }
    }
}
