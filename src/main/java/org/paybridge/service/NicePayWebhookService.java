package org.paybridge.service;

import lombok.RequiredArgsConstructor;
import org.paybridge.domain.Payment;
import org.paybridge.domain.constant.PaymentStatus;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.gateway.nice.dto.NicePayWebhookPayload;
import org.paybridge.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NicePayWebhookService {

    private final PaymentRepository paymentRepository;
    private final OrderService orderService;

    @Transactional
    public void handle(NicePayWebhookPayload payload) {
        if (!NicePayWebhookPayload.RESULT_CODE_SUCCESS.equals(payload.getResultCode())) {
            return;
        }

        Long orderId;
        try {
            orderId = Long.parseLong(payload.getOrderId());
        } catch (NumberFormatException e) {
            return;
        }

        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PAYMENT_NOT_FOUND));

        switch (payload.getStatus()) {
            case NicePayWebhookPayload.STATUS_PAID -> {
                if (payment.getStatus() != PaymentStatus.COMPLETED) {
                    payment.complete();
                    orderService.confirm(orderId);
                }
            }
            case NicePayWebhookPayload.STATUS_CANCELLED -> {
                if (payment.getStatus() != PaymentStatus.CANCELLED) {
                    payment.cancel();
                    orderService.cancel(orderId);
                }
            }
            default -> { }
        }
    }
}
