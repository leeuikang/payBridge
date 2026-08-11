package org.paybridge.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.paybridge.domain.Order;
import org.paybridge.domain.Payment;
import org.paybridge.domain.PaymentMethod;
import org.paybridge.domain.User;
import org.paybridge.domain.constant.OrderStatus;
import org.paybridge.domain.constant.PaymentGatewayProvider;
import org.paybridge.domain.constant.PaymentMethodType;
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
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    private static final Long USER_ID = 1L;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentMethodRepository paymentMethodRepository;

    @Mock
    private OrderService orderService;

    @Mock
    private PaymentGatewayFactory paymentGatewayFactory;

    @Mock
    private PaymentGateway paymentGateway;

    @Mock
    private PlatformTransactionManager transactionManager;

    @InjectMocks
    private PaymentService paymentService;

    private User buildUser(Long id) {
        User user = User.builder()
                .email("test@example.com")
                .name("테스트")
                .password("encoded")
                .build();
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private Order buildOrder(int totalAmount) {
        return buildOrder(totalAmount, OrderStatus.PENDING);
    }

    private Order buildOrder(int totalAmount, OrderStatus status) {
        return Order.builder()
                .user(buildUser(USER_ID))
                .status(status)
                .totalAmount(totalAmount)
                .shippingAddress("서울시 강남구")
                .build();
    }

    private PaymentMethod buildPaymentMethod(Long userId) {
        return PaymentMethod.builder()
                .user(buildUser(userId))
                .type(PaymentMethodType.CARD)
                .gatewayProvider(PaymentGatewayProvider.TOSS)
                .maskedNumber("************1234")
                .isDefault(true)
                .build();
    }

    private Payment buildPaymentWithUser(PaymentStatus status) {
        Order order = buildOrder(10000);
        PaymentMethod paymentMethod = buildPaymentMethod(USER_ID);
        return Payment.builder()
                .order(order)
                .paymentMethod(paymentMethod)
                .amount(10000)
                .status(status)
                .build();
    }

    @Test
    void pay_정상_결제가_완료된다() {
        Order order = buildOrder(10000);
        PaymentMethod paymentMethod = buildPaymentMethod(USER_ID);
        PaymentRequest request = PaymentRequest.builder()
                .orderId(1L)
                .paymentMethodId(1L)
                .amount(10000)
                .build();
        Payment savedPayment = Payment.builder()
                .order(order)
                .paymentMethod(paymentMethod)
                .amount(10000)
                .status(PaymentStatus.PROCESSING)
                .build();

        given(orderService.findByIdWithUser(1L)).willReturn(order);
        given(paymentMethodRepository.findById(1L)).willReturn(Optional.of(paymentMethod));
        given(paymentRepository.save(any())).willReturn(savedPayment);
        given(paymentRepository.findById(any())).willReturn(Optional.of(savedPayment));
        given(paymentGatewayFactory.getGateway(PaymentGatewayProvider.TOSS)).willReturn(paymentGateway);
        given(paymentGateway.charge(any())).willReturn(PaymentGatewayResult.success("toss_key_123"));

        Payment result = paymentService.pay(USER_ID, request);

        assertThat(result.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(result.getAmount()).isEqualTo(10000);
        assertThat(result.getGatewayPaymentKey()).isEqualTo("toss_key_123");
        assertThat(result.getGatewayTransactionId()).isEqualTo("toss_key_123");
        verify(orderService).confirm(any());
    }

    @Test
    void pay_취소식별자와_canonical_거래ID가_다른_PG사면_gatewayPaymentKey는_취소식별자로_반영된다() {
        Order order = buildOrder(10000);
        PaymentMethod paymentMethod = buildPaymentMethod(USER_ID);
        PaymentRequest request = PaymentRequest.builder()
                .orderId(1L)
                .paymentMethodId(1L)
                .amount(10000)
                .build();
        Payment savedPayment = Payment.builder()
                .order(order)
                .paymentMethod(paymentMethod)
                .amount(10000)
                .status(PaymentStatus.PROCESSING)
                .gatewayPaymentKey("naver_payment_id_123")
                .build();

        given(orderService.findByIdWithUser(1L)).willReturn(order);
        given(paymentMethodRepository.findById(1L)).willReturn(Optional.of(paymentMethod));
        given(paymentRepository.save(any())).willReturn(savedPayment);
        given(paymentRepository.findById(any())).willReturn(Optional.of(savedPayment));
        given(paymentGatewayFactory.getGateway(PaymentGatewayProvider.TOSS)).willReturn(paymentGateway);
        given(paymentGateway.charge(any())).willReturn(
                PaymentGatewayResult.success("naver_payment_id_123", "pay_hist_id_abc"));

        Payment result = paymentService.pay(USER_ID, request);

        assertThat(result.getGatewayPaymentKey()).isEqualTo("naver_payment_id_123");
        assertThat(result.getGatewayTransactionId()).isEqualTo("pay_hist_id_abc");
    }

    @Test
    void pay_게이트웨이_에러시_결제_실패한다() {
        Order order = buildOrder(10000);
        PaymentMethod paymentMethod = buildPaymentMethod(USER_ID);
        PaymentRequest request = PaymentRequest.builder()
                .orderId(1L)
                .paymentMethodId(1L)
                .amount(10000)
                .build();
        Payment savedPayment = Payment.builder()
                .order(order)
                .paymentMethod(paymentMethod)
                .amount(10000)
                .status(PaymentStatus.PROCESSING)
                .build();

        given(orderService.findByIdWithUser(1L)).willReturn(order);
        given(paymentMethodRepository.findById(1L)).willReturn(Optional.of(paymentMethod));
        given(paymentRepository.save(any())).willReturn(savedPayment);
        given(paymentRepository.findById(any())).willReturn(Optional.of(savedPayment));
        given(paymentGatewayFactory.getGateway(PaymentGatewayProvider.TOSS)).willReturn(paymentGateway);
        given(paymentGateway.charge(any())).willReturn(
                PaymentGatewayResult.failure("CARD_DECLINED", "카드 한도 초과"));

        assertThatThrownBy(() -> paymentService.pay(USER_ID, request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.PAYMENT_GATEWAY_ERROR);
        assertThat(savedPayment.getStatus()).isEqualTo(PaymentStatus.FAILED);
    }

    @Test
    void pay_게이트웨이_일시적오류시_PROCESSING_유지된다() {
        Order order = buildOrder(10000);
        PaymentMethod paymentMethod = buildPaymentMethod(USER_ID);
        PaymentRequest request = PaymentRequest.builder()
                .orderId(1L)
                .paymentMethodId(1L)
                .amount(10000)
                .build();
        Payment savedPayment = Payment.builder()
                .order(order)
                .paymentMethod(paymentMethod)
                .amount(10000)
                .status(PaymentStatus.PROCESSING)
                .build();

        given(orderService.findByIdWithUser(1L)).willReturn(order);
        given(paymentMethodRepository.findById(1L)).willReturn(Optional.of(paymentMethod));
        given(paymentRepository.save(any())).willReturn(savedPayment);
        given(paymentGatewayFactory.getGateway(PaymentGatewayProvider.TOSS)).willReturn(paymentGateway);
        given(paymentGateway.charge(any())).willReturn(
                PaymentGatewayResult.transientFailure("GATEWAY_UNAVAILABLE", "게이트웨이 연결 불가"));

        assertThatThrownBy(() -> paymentService.pay(USER_ID, request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.PAYMENT_GATEWAY_TIMEOUT);
        assertThat(savedPayment.getStatus()).isEqualTo(PaymentStatus.PROCESSING); // PROCESSING 유지
    }

    @Test
    void pay_다른_사용자의_주문이면_예외가_발생한다() {
        Order order = buildOrder(10000);
        PaymentRequest request = PaymentRequest.builder()
                .orderId(1L)
                .paymentMethodId(1L)
                .amount(10000)
                .build();

        given(orderService.findByIdWithUser(1L)).willReturn(order);

        assertThatThrownBy(() -> paymentService.pay(99L, request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCESS_DENIED);
    }

    @Test
    void pay_결제_금액이_주문_금액과_다르면_예외가_발생한다() {
        Order order = buildOrder(10000);
        PaymentRequest request = PaymentRequest.builder()
                .orderId(1L)
                .paymentMethodId(1L)
                .amount(5000)
                .build();

        given(orderService.findByIdWithUser(1L)).willReturn(order);

        assertThatThrownBy(() -> paymentService.pay(USER_ID, request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_PAYMENT_AMOUNT);
    }

    @Test
    void pay_존재하지_않는_결제수단이면_예외가_발생한다() {
        Order order = buildOrder(10000);
        PaymentRequest request = PaymentRequest.builder()
                .orderId(1L)
                .paymentMethodId(99L)
                .amount(10000)
                .build();

        given(orderService.findByIdWithUser(1L)).willReturn(order);
        given(paymentMethodRepository.findById(99L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> paymentService.pay(USER_ID, request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PAYMENT_METHOD_NOT_FOUND);
    }

    @Test
    void pay_다른_사용자의_결제수단이면_예외가_발생한다() {
        Order order = buildOrder(10000);
        PaymentMethod otherUsersPaymentMethod = buildPaymentMethod(99L);
        PaymentRequest request = PaymentRequest.builder()
                .orderId(1L)
                .paymentMethodId(2L)
                .amount(10000)
                .build();

        given(orderService.findByIdWithUser(1L)).willReturn(order);
        given(paymentMethodRepository.findById(2L)).willReturn(Optional.of(otherUsersPaymentMethod));

        assertThatThrownBy(() -> paymentService.pay(USER_ID, request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCESS_DENIED);
    }

    @Test
    void pay_이미_결제가_존재하는_주문이면_예외가_발생한다() {
        Order order = buildOrder(10000);
        PaymentRequest request = PaymentRequest.builder()
                .orderId(1L)
                .paymentMethodId(1L)
                .amount(10000)
                .build();
        Payment existingPayment = buildPaymentWithUser(PaymentStatus.COMPLETED);

        given(orderService.findByIdWithUser(1L)).willReturn(order);
        given(paymentRepository.findByOrderId(any())).willReturn(Optional.of(existingPayment));

        assertThatThrownBy(() -> paymentService.pay(USER_ID, request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PAYMENT_ALREADY_EXISTS);
    }

    @Test
    void pay_동시요청으로_주문에_결제가_중복_저장되면_예외가_발생한다() {
        Order order = buildOrder(10000);
        PaymentMethod paymentMethod = buildPaymentMethod(USER_ID);
        PaymentRequest request = PaymentRequest.builder()
                .orderId(1L)
                .paymentMethodId(1L)
                .amount(10000)
                .build();

        given(orderService.findByIdWithUser(1L)).willReturn(order);
        given(paymentRepository.findByOrderId(any())).willReturn(Optional.empty());
        given(paymentMethodRepository.findById(1L)).willReturn(Optional.of(paymentMethod));
        given(paymentRepository.save(any())).willThrow(new DataIntegrityViolationException("order_id UNIQUE 위반"));

        assertThatThrownBy(() -> paymentService.pay(USER_ID, request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PAYMENT_ALREADY_EXISTS);
    }

    @Test
    void pay_취소된_주문이면_예외가_발생한다() {
        Order cancelledOrder = buildOrder(10000, OrderStatus.CANCELLED);
        PaymentRequest request = PaymentRequest.builder()
                .orderId(1L)
                .paymentMethodId(1L)
                .amount(10000)
                .build();

        given(orderService.findByIdWithUser(1L)).willReturn(cancelledOrder);

        assertThatThrownBy(() -> paymentService.pay(USER_ID, request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ORDER_NOT_PAYABLE);
        // 취소된 주문이 결제로 되살아나지 않아야 한다
        assertThat(cancelledOrder.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        verify(orderService, never()).confirm(any());
    }

    @Test
    void pay_이미_확정된_주문이면_예외가_발생한다() {
        Order confirmedOrder = buildOrder(10000, OrderStatus.CONFIRMED);
        PaymentRequest request = PaymentRequest.builder()
                .orderId(1L)
                .paymentMethodId(1L)
                .amount(10000)
                .build();

        given(orderService.findByIdWithUser(1L)).willReturn(confirmedOrder);

        assertThatThrownBy(() -> paymentService.pay(USER_ID, request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ORDER_NOT_PAYABLE);
    }

    @Test
    void cancel_결제가_취소된다() {
        Payment payment = buildPaymentWithUser(PaymentStatus.PROCESSING);

        given(paymentRepository.findByIdWithUser(1L)).willReturn(Optional.of(payment));
        given(paymentRepository.findById(any())).willReturn(Optional.of(payment));

        paymentService.cancel(USER_ID, 1L);

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.CANCELLED);
    }

    @Test
    void cancel_주문_취소는_멱등_메서드로_반영된다() {
        // PG 취소 성공 후 실행되는 Tx2에서 예외가 나면 PG·DB 불일치가 남으므로,
        // 이미 취소된 주문에도 예외를 던지지 않는 cancelIfNotCancelled를 사용해야 한다
        Payment payment = buildPaymentWithUser(PaymentStatus.PROCESSING);

        given(paymentRepository.findByIdWithUser(1L)).willReturn(Optional.of(payment));
        given(paymentRepository.findById(any())).willReturn(Optional.of(payment));

        paymentService.cancel(USER_ID, 1L);

        verify(orderService).cancelIfNotCancelled(any());
        verify(orderService, never()).cancel(any());
    }

    @Test
    void cancel_다른_사용자의_결제이면_예외가_발생한다() {
        Payment payment = buildPaymentWithUser(PaymentStatus.PROCESSING);

        given(paymentRepository.findByIdWithUser(1L)).willReturn(Optional.of(payment));

        assertThatThrownBy(() -> paymentService.cancel(99L, 1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCESS_DENIED);
    }

    @Test
    void cancel_이미_취소된_결제면_예외가_발생한다() {
        Payment payment = buildPaymentWithUser(PaymentStatus.CANCELLED);

        given(paymentRepository.findByIdWithUser(1L)).willReturn(Optional.of(payment));

        assertThatThrownBy(() -> paymentService.cancel(USER_ID, 1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PAYMENT_ALREADY_CANCELLED);
    }

    @Test
    void cancel_이미_완료된_결제면_예외가_발생한다() {
        Payment payment = buildPaymentWithUser(PaymentStatus.COMPLETED);

        given(paymentRepository.findByIdWithUser(1L)).willReturn(Optional.of(payment));

        assertThatThrownBy(() -> paymentService.cancel(USER_ID, 1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PAYMENT_ALREADY_COMPLETED);
    }

    @Test
    void requestRefund_완료된_결제는_환불_요청된다() {
        Payment payment = buildPaymentWithUser(PaymentStatus.COMPLETED);

        given(paymentRepository.findByIdWithUser(1L)).willReturn(Optional.of(payment));

        paymentService.requestRefund(USER_ID, 1L);

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUND_REQUESTED);
    }

    @Test
    void requestRefund_완료되지_않은_결제는_환불_요청이_불가하다() {
        Payment payment = buildPaymentWithUser(PaymentStatus.PROCESSING);

        given(paymentRepository.findByIdWithUser(1L)).willReturn(Optional.of(payment));

        assertThatThrownBy(() -> paymentService.requestRefund(USER_ID, 1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PAYMENT_REFUND_NOT_ALLOWED);
    }
}
