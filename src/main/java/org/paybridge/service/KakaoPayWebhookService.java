package org.paybridge.service;

import lombok.RequiredArgsConstructor;
import org.paybridge.domain.Payment;
import org.paybridge.domain.constant.PaymentStatus;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.gateway.kakao.dto.KakaoPayWebhookPayload;
import org.paybridge.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
            return;
        }

        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PAYMENT_NOT_FOUND));

        switch (payload.getStatus()) {
            case KakaoPayWebhookPayload.STATUS_SUCCESS_PAYMENT -> {
                if (payment.getStatus() != PaymentStatus.COMPLETED) {
                    payment.complete();
                    orderService.confirm(orderId);
                }
            }
            case KakaoPayWebhookPayload.STATUS_CANCEL_PAYMENT -> {
                if (payment.getStatus() != PaymentStatus.CANCELLED) {
                    payment.cancel();
                    orderService.cancel(orderId);
                }
            }
            default -> { }
        }
    }
}
