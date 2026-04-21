package org.paybridge.service;

import lombok.RequiredArgsConstructor;
import org.paybridge.domain.Order;
import org.paybridge.domain.Payment;
import org.paybridge.domain.PaymentMethod;
import org.paybridge.domain.constant.PaymentStatus;
import org.paybridge.dto.request.PaymentRequest;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.repository.PaymentMethodRepository;
import org.paybridge.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentMethodRepository paymentMethodRepository;
    private final OrderService orderService;

    @Transactional(readOnly = true)
    public Payment findById(Long paymentId) {
        return paymentRepository.findById(paymentId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PAYMENT_NOT_FOUND));
    }

    @Transactional
    public Payment pay(PaymentRequest request) {
        Order order = orderService.findById(request.getOrderId());

        if (order.getTotalAmount() != request.getAmount()) {
            throw new BusinessException(ErrorCode.INVALID_PAYMENT_AMOUNT);
        }

        PaymentMethod paymentMethod = paymentMethodRepository.findById(request.getPaymentMethodId())
                .orElseThrow(() -> new BusinessException(ErrorCode.PAYMENT_METHOD_NOT_FOUND));

        Payment payment = Payment.builder()
                .order(order)
                .paymentMethod(paymentMethod)
                .amount(request.getAmount())
                .status(PaymentStatus.PROCESSING)
                .build();

        payment.complete();
        order.confirm();

        return paymentRepository.save(payment);
    }

    @Transactional
    public void cancel(Long paymentId) {
        Payment payment = findById(paymentId);

        if (payment.getStatus() == PaymentStatus.CANCELLED) {
            throw new BusinessException(ErrorCode.PAYMENT_ALREADY_CANCELLED);
        }
        if (payment.getStatus() == PaymentStatus.COMPLETED) {
            throw new BusinessException(ErrorCode.PAYMENT_ALREADY_COMPLETED);
        }

        payment.cancel();
        orderService.cancel(payment.getOrder().getId());
    }

    @Transactional
    public void requestRefund(Long paymentId) {
        Payment payment = findById(paymentId);

        if (payment.getStatus() != PaymentStatus.COMPLETED) {
            throw new BusinessException(ErrorCode.PAYMENT_REFUND_NOT_ALLOWED);
        }

        payment.requestRefund();
    }
}
