package org.paybridge.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.paybridge.domain.Order;
import org.paybridge.domain.Payment;
import org.paybridge.domain.PaymentMethod;
import org.paybridge.domain.constant.PaymentStatus;
import org.paybridge.dto.request.PaymentRequest;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.gateway.PaymentGatewayFactory;
import org.paybridge.gateway.PaymentGatewayResult;
import org.paybridge.repository.PaymentMethodRepository;
import org.paybridge.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentMethodRepository paymentMethodRepository;
    private final OrderService orderService;
    private final PaymentGatewayFactory paymentGatewayFactory;

    @Transactional(readOnly = true)
    public Payment findById(Long userId, Long paymentId) {
        return findByIdAndVerifyOwnership(userId, paymentId);
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public Payment pay(Long userId, PaymentRequest request) {
        log.info("Payment initiated orderId={} amount={} userId={}", request.getOrderId(), request.getAmount(), userId);

        Order order = orderService.findByIdWithUser(request.getOrderId());

        if (!order.getUser().getId().equals(userId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }

        if (order.getTotalAmount() != request.getAmount()) {
            throw new BusinessException(ErrorCode.INVALID_PAYMENT_AMOUNT);
        }

        PaymentMethod paymentMethod = paymentMethodRepository.findById(request.getPaymentMethodId())
                .orElseThrow(() -> new BusinessException(ErrorCode.PAYMENT_METHOD_NOT_FOUND));

        if (!paymentMethod.getUser().getId().equals(userId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }

        Payment payment = paymentRepository.save(Payment.builder()
                .order(order)
                .paymentMethod(paymentMethod)
                .amount(request.getAmount())
                .gatewayPaymentKey(request.getGatewayPaymentKey())
                .status(PaymentStatus.PROCESSING)
                .build());

        PaymentGatewayResult result = paymentGatewayFactory
                .getGateway(paymentMethod.getGatewayProvider())
                .charge(payment);

        if (result.isSuccess()) {
            payment.complete();
            order.confirm();
            log.info("Payment completed paymentId={} orderId={}", payment.getId(), request.getOrderId());
        } else {
            payment.fail();
            log.warn("Payment failed paymentId={} orderId={} errorCode={}", payment.getId(), request.getOrderId(), result.getErrorCode());
            throw new BusinessException(ErrorCode.PAYMENT_GATEWAY_ERROR);
        }

        return payment;
    }

    @Transactional
    public void cancel(Long userId, Long paymentId) {
        log.info("Payment cancel requested paymentId={} userId={}", paymentId, userId);
        Payment payment = findByIdAndVerifyOwnership(userId, paymentId);

        if (payment.getStatus() == PaymentStatus.CANCELLED) {
            throw new BusinessException(ErrorCode.PAYMENT_ALREADY_CANCELLED);
        }
        if (payment.getStatus() == PaymentStatus.COMPLETED) {
            throw new BusinessException(ErrorCode.PAYMENT_ALREADY_COMPLETED);
        }

        if (payment.getGatewayPaymentKey() != null) {
            PaymentGatewayResult result = paymentGatewayFactory
                    .getGateway(payment.getPaymentMethod().getGatewayProvider())
                    .cancel(payment);
            if (!result.isSuccess()) {
                throw new BusinessException(ErrorCode.PAYMENT_GATEWAY_ERROR);
            }
        }

        payment.cancel();
        orderService.cancel(payment.getOrder().getId());
        log.info("Payment cancelled paymentId={}", paymentId);
    }

    @Transactional
    public void requestRefund(Long userId, Long paymentId) {
        Payment payment = findByIdAndVerifyOwnership(userId, paymentId);

        if (payment.getStatus() != PaymentStatus.COMPLETED) {
            throw new BusinessException(ErrorCode.PAYMENT_REFUND_NOT_ALLOWED);
        }

        payment.requestRefund();
        log.info("Refund requested paymentId={} userId={}", paymentId, userId);
    }

    private Payment findByIdAndVerifyOwnership(Long userId, Long paymentId) {
        Payment payment = paymentRepository.findByIdWithUser(paymentId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PAYMENT_NOT_FOUND));
        if (!payment.getPaymentMethod().getUser().getId().equals(userId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        return payment;
    }
}
