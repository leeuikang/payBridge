package org.paybridge.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.paybridge.domain.Payment;
import org.paybridge.domain.constant.PaymentStatus;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.gateway.kakao.dto.KakaoPayWebhookPayload;
import org.paybridge.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class KakaoPayWebhookService {

    private final PaymentRepository paymentRepository;
    private final OrderService orderService;

    @Transactional
    public void handle(KakaoPayWebhookPayload payload) {
        Long orderId;
        try {
            orderId = Long.parseLong(payload.getPartnerOrderId());
        } catch (NumberFormatException e) {
            log.warn("Webhook from KAKAO ignored: invalid orderId value={}", payload.getPartnerOrderId());
            return;
        }

        String status = payload.getStatus();
        log.info("Webhook received from KAKAO orderId={} status={}", orderId, status);

        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PAYMENT_NOT_FOUND));

        switch (status) {
            case KakaoPayWebhookPayload.STATUS_SUCCESS_PAYMENT -> {
                if (payment.getStatus() != PaymentStatus.COMPLETED) {
                    payment.complete();
                    orderService.confirm(orderId);
                    log.info("Payment completed from KAKAO orderId={}", orderId);
                } else {
                    log.warn("Webhook from KAKAO ignored: payment already completed orderId={}", orderId);
                }
            }
            case KakaoPayWebhookPayload.STATUS_CANCEL_PAYMENT -> {
                if (payment.getStatus() != PaymentStatus.CANCELLED) {
                    payment.cancel();
                    orderService.cancel(orderId);
                    log.info("Payment cancelled from KAKAO orderId={}", orderId);
                } else {
                    log.warn("Webhook from KAKAO ignored: payment already cancelled orderId={}", orderId);
                }
            }
            default -> log.warn("Webhook from KAKAO ignored: unknown status={} orderId={}", status, orderId);
        }
    }
}
