package org.paybridge.service;

import lombok.RequiredArgsConstructor;
import org.paybridge.domain.Payment;
import org.paybridge.domain.constant.PaymentStatus;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.gateway.toss.dto.TossWebhookPayload;
import org.paybridge.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TossWebhookService {

    private final PaymentRepository paymentRepository;
    private final OrderService orderService;

    @Transactional
    public void handle(TossWebhookPayload payload) {
        if (!TossWebhookPayload.EVENT_PAYMENT_STATUS_CHANGED.equals(payload.getEventType())) {
            return;
        }

        Long orderId;
        try {
            orderId = Long.parseLong(payload.getData().getOrderId());
        } catch (NumberFormatException e) {
            return;
        }
        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PAYMENT_NOT_FOUND));

        switch (payload.getData().getStatus()) {
            case TossWebhookPayload.STATUS_DONE -> {
                if (payment.getStatus() != PaymentStatus.COMPLETED) {
                    payment.complete();
                    orderService.confirm(orderId);
                }
            }
            case TossWebhookPayload.STATUS_CANCELED -> {
                if (payment.getStatus() != PaymentStatus.CANCELLED) {
                    payment.cancel();
                    orderService.cancel(orderId);
                }
            }
            default -> { }
        }
    }
}
