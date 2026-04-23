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
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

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
        return Order.builder()
                .user(buildUser(USER_ID))
                .status(OrderStatus.PENDING)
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
        // Arrange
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
                .status(PaymentStatus.COMPLETED)
                .build();

        given(orderService.findByIdWithUser(1L)).willReturn(order);
        given(paymentMethodRepository.findById(1L)).willReturn(Optional.of(paymentMethod));
        given(paymentRepository.save(any())).willReturn(savedPayment);
        given(paymentGatewayFactory.getGateway(PaymentGatewayProvider.TOSS)).willReturn(paymentGateway);
        given(paymentGateway.charge(any())).willReturn(PaymentGatewayResult.success("toss_key_123"));

        // Act
        Payment result = paymentService.pay(USER_ID, request);

        // Assert
        assertThat(result.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(result.getAmount()).isEqualTo(10000);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void pay_다른_사용자의_주문이면_예외가_발생한다() {
        // Arrange
        Order order = buildOrder(10000);
        PaymentRequest request = PaymentRequest.builder()
                .orderId(1L)
                .paymentMethodId(1L)
                .amount(10000)
                .build();

        given(orderService.findByIdWithUser(1L)).willReturn(order);

        // Act & Assert
        assertThatThrownBy(() -> paymentService.pay(99L, request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCESS_DENIED);
    }

    @Test
    void pay_결제_금액이_주문_금액과_다르면_예외가_발생한다() {
        // Arrange
        Order order = buildOrder(10000);
        PaymentRequest request = PaymentRequest.builder()
                .orderId(1L)
                .paymentMethodId(1L)
                .amount(5000)
                .build();

        given(orderService.findByIdWithUser(1L)).willReturn(order);

        // Act & Assert
        assertThatThrownBy(() -> paymentService.pay(USER_ID, request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_PAYMENT_AMOUNT);
    }

    @Test
    void pay_존재하지_않는_결제수단이면_예외가_발생한다() {
        // Arrange
        Order order = buildOrder(10000);
        PaymentRequest request = PaymentRequest.builder()
                .orderId(1L)
                .paymentMethodId(99L)
                .amount(10000)
                .build();

        given(orderService.findByIdWithUser(1L)).willReturn(order);
        given(paymentMethodRepository.findById(99L)).willReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> paymentService.pay(USER_ID, request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PAYMENT_METHOD_NOT_FOUND);
    }

    @Test
    void pay_다른_사용자의_결제수단이면_예외가_발생한다() {
        // Arrange
        Order order = buildOrder(10000);
        PaymentMethod otherUsersPaymentMethod = buildPaymentMethod(99L);
        PaymentRequest request = PaymentRequest.builder()
                .orderId(1L)
                .paymentMethodId(2L)
                .amount(10000)
                .build();

        given(orderService.findByIdWithUser(1L)).willReturn(order);
        given(paymentMethodRepository.findById(2L)).willReturn(Optional.of(otherUsersPaymentMethod));

        // Act & Assert
        assertThatThrownBy(() -> paymentService.pay(USER_ID, request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCESS_DENIED);
    }

    @Test
    void cancel_결제가_취소된다() {
        // Arrange
        Payment payment = buildPaymentWithUser(PaymentStatus.PROCESSING);

        given(paymentRepository.findByIdWithUser(1L)).willReturn(Optional.of(payment));

        // Act
        paymentService.cancel(USER_ID, 1L);

        // Assert
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.CANCELLED);
    }

    @Test
    void cancel_다른_사용자의_결제이면_예외가_발생한다() {
        // Arrange
        Payment payment = buildPaymentWithUser(PaymentStatus.PROCESSING);

        given(paymentRepository.findByIdWithUser(1L)).willReturn(Optional.of(payment));

        // Act & Assert
        assertThatThrownBy(() -> paymentService.cancel(99L, 1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCESS_DENIED);
    }

    @Test
    void cancel_이미_취소된_결제면_예외가_발생한다() {
        // Arrange
        Payment payment = buildPaymentWithUser(PaymentStatus.CANCELLED);

        given(paymentRepository.findByIdWithUser(1L)).willReturn(Optional.of(payment));

        // Act & Assert
        assertThatThrownBy(() -> paymentService.cancel(USER_ID, 1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PAYMENT_ALREADY_CANCELLED);
    }

    @Test
    void cancel_이미_완료된_결제면_예외가_발생한다() {
        // Arrange
        Payment payment = buildPaymentWithUser(PaymentStatus.COMPLETED);

        given(paymentRepository.findByIdWithUser(1L)).willReturn(Optional.of(payment));

        // Act & Assert
        assertThatThrownBy(() -> paymentService.cancel(USER_ID, 1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PAYMENT_ALREADY_COMPLETED);
    }

    @Test
    void requestRefund_완료된_결제는_환불_요청된다() {
        // Arrange
        Payment payment = buildPaymentWithUser(PaymentStatus.COMPLETED);

        given(paymentRepository.findByIdWithUser(1L)).willReturn(Optional.of(payment));

        // Act
        paymentService.requestRefund(USER_ID, 1L);

        // Assert
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUND_REQUESTED);
    }

    @Test
    void requestRefund_완료되지_않은_결제는_환불_요청이_불가하다() {
        // Arrange
        Payment payment = buildPaymentWithUser(PaymentStatus.PROCESSING);

        given(paymentRepository.findByIdWithUser(1L)).willReturn(Optional.of(payment));

        // Act & Assert
        assertThatThrownBy(() -> paymentService.requestRefund(USER_ID, 1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PAYMENT_REFUND_NOT_ALLOWED);
    }
}
