package org.paybridge.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.paybridge.domain.Order;
import org.paybridge.domain.Payment;
import org.paybridge.domain.PaymentMethod;
import org.paybridge.domain.constant.OrderStatus;
import org.paybridge.domain.constant.PaymentStatus;
import org.paybridge.dto.request.PaymentRequest;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.gateway.PaymentGateway;
import org.paybridge.gateway.PaymentGatewayFactory;
import org.paybridge.gateway.PaymentGatewayResult;
import org.paybridge.repository.PaymentMethodRepository;
import org.paybridge.repository.PaymentRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.atomic.AtomicReference;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentMethodRepository paymentMethodRepository;
    private final OrderService orderService;
    private final PaymentGatewayFactory paymentGatewayFactory;
    private final PlatformTransactionManager transactionManager;

    @Transactional(readOnly = true)
    public Payment findById(Long userId, Long paymentId) {
        return findByIdAndVerifyOwnership(userId, paymentId);
    }

    /**
     * 결제 처리. 트랜잭션을 두 단계로 분리해 PG API 호출 중 DB 커넥션을 점유하지 않음.
     * docs/COMPENSATION.md 참고.
     */
    public Payment pay(Long userId, PaymentRequest request) {
        log.info("Payment initiated orderId={} amount={} userId={}", request.getOrderId(), request.getAmount(), userId);

        TransactionTemplate tx = new TransactionTemplate(transactionManager);

        // Tx1: 검증 및 PROCESSING 상태 저장 (PG API 호출 전 커밋 — DB 커넥션 미점유)
        AtomicReference<PaymentGateway> gateway = new AtomicReference<>();
        Payment payment;
        try {
            payment = tx.execute(status -> {
                Order order = orderService.findByIdWithUser(request.getOrderId());
                if (!order.getUser().getId().equals(userId)) {
                    throw new BusinessException(ErrorCode.ACCESS_DENIED);
                }
                // PENDING 주문만 결제 가능 — 취소된 주문이 결제 성공 시 confirm()으로 되살아나는 것을 막는다
                if (order.getStatus() != OrderStatus.PENDING) {
                    throw new BusinessException(ErrorCode.ORDER_NOT_PAYABLE);
                }
                if (order.getTotalAmount() != request.getAmount()) {
                    throw new BusinessException(ErrorCode.INVALID_PAYMENT_AMOUNT);
                }
                if (paymentRepository.findByOrderId(order.getId()).isPresent()) {
                    throw new BusinessException(ErrorCode.PAYMENT_ALREADY_EXISTS);
                }
                PaymentMethod paymentMethod = paymentMethodRepository.findById(request.getPaymentMethodId())
                        .orElseThrow(() -> new BusinessException(ErrorCode.PAYMENT_METHOD_NOT_FOUND));
                if (!paymentMethod.getUser().getId().equals(userId)) {
                    throw new BusinessException(ErrorCode.ACCESS_DENIED);
                }
                // 게이트웨이 해석을 PROCESSING 저장 전에 수행한다 — 저장 후에 실패하면 결제는
                // PROCESSING으로 남고 order_id UNIQUE 제약 때문에 해당 주문은 재결제가 영구히 불가능해진다.
                // docs/EXCEPTION_FINDINGS.md E-2 참고.
                gateway.set(paymentGatewayFactory.getGateway(paymentMethod.getGatewayProvider()));
                return paymentRepository.save(Payment.builder()
                        .order(order)
                        .paymentMethod(paymentMethod)
                        .amount(request.getAmount())
                        .gatewayPaymentKey(request.getGatewayPaymentKey())
                        .status(PaymentStatus.PROCESSING)
                        .build());
            });
        } catch (DataIntegrityViolationException e) {
            // 동시 요청으로 findByOrderId 체크를 동시에 통과한 뒤 order_id UNIQUE 제약에서 충돌한 경우
            log.warn("Payment concurrent duplicate detected orderId={}", request.getOrderId());
            throw new BusinessException(ErrorCode.PAYMENT_ALREADY_EXISTS);
        }

        // PG API 호출 (트랜잭션 외부 — DB 커넥션 미점유)
        PaymentGatewayResult result = gateway.get().charge(payment);

        if (result.isSuccess()) {
            tx.execute(status -> {
                Payment p = paymentRepository.findById(payment.getId()).orElseThrow();
                p.recordGatewaySuccess(result.getCancelReferenceId(), result.getGatewayTransactionId());
                p.complete();
                orderService.confirm(payment.getOrder().getId());
                return null;
            });
            // 반환 객체 상태 동기화 (LazyInitializationException 방지)
            payment.recordGatewaySuccess(result.getCancelReferenceId(), result.getGatewayTransactionId());
            payment.complete();
            log.info("Payment completed paymentId={} orderId={} gatewayTransactionId={}",
                    payment.getId(), payment.getOrder().getId(), result.getGatewayTransactionId());
        } else if (result.isTransientError()) {
            // 타임아웃/네트워크 오류 — PG 처리 여부 불명확. PROCESSING 유지, 운영팀 확인 필요
            log.warn("Payment gateway transient failure paymentId={} orderId={} errorCode={} — manual review required",
                    payment.getId(), payment.getOrder().getId(), result.getErrorCode());
            throw new BusinessException(ErrorCode.PAYMENT_GATEWAY_TIMEOUT);
        } else {
            tx.execute(status -> {
                Payment p = paymentRepository.findById(payment.getId()).orElseThrow();
                p.fail();
                return null;
            });
            log.warn("Payment failed paymentId={} orderId={} errorCode={}", payment.getId(), payment.getOrder().getId(), result.getErrorCode());
            throw new BusinessException(ErrorCode.PAYMENT_GATEWAY_ERROR);
        }

        return payment;
    }

    /**
     * 결제 취소. PG 취소 API 성공 후 즉시 별도 트랜잭션으로 DB 업데이트해 PG·DB 불일치를 방지함.
     * docs/COMPENSATION.md 참고.
     */
    public void cancel(Long userId, Long paymentId) {
        log.info("Payment cancel requested paymentId={} userId={}", paymentId, userId);

        TransactionTemplate tx = new TransactionTemplate(transactionManager);

        // Tx1: 소유권·상태 검증, 세션 내에서 orderId 캡처
        AtomicReference<Long> orderId = new AtomicReference<>();
        Payment payment = tx.execute(status -> {
            Payment p = findByIdAndVerifyOwnership(userId, paymentId);
            if (p.getStatus() == PaymentStatus.CANCELLED) {
                throw new BusinessException(ErrorCode.PAYMENT_ALREADY_CANCELLED);
            }
            if (p.getStatus() == PaymentStatus.COMPLETED) {
                throw new BusinessException(ErrorCode.PAYMENT_ALREADY_COMPLETED);
            }
            orderId.set(p.getOrder().getId());
            return p;
        });

        // PG 취소 API 호출 (트랜잭션 외부)
        if (payment.getGatewayPaymentKey() != null) {
            PaymentGatewayResult result = paymentGatewayFactory
                    .getGateway(payment.getPaymentMethod().getGatewayProvider())
                    .cancel(payment);
            if (!result.isSuccess()) {
                throw new BusinessException(ErrorCode.PAYMENT_GATEWAY_ERROR);
            }
        }

        // Tx2: DB 상태 업데이트 (PG 취소 성공 후 즉시 커밋 — 불일치 방지)
        tx.execute(status -> {
            Payment p = paymentRepository.findById(payment.getId()).orElseThrow();
            p.cancel();
            // 이미 취소된 주문이어도 예외를 던지지 않는다 — PG 취소가 성공한 뒤이므로
            // 여기서 롤백되면 PG는 취소, DB는 PROCESSING인 불일치가 남는다.
            orderService.cancelIfNotCancelled(orderId.get());
            return null;
        });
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
