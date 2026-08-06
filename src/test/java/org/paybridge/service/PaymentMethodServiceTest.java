package org.paybridge.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.paybridge.domain.PaymentMethod;
import org.paybridge.domain.User;
import org.paybridge.domain.constant.PaymentGatewayProvider;
import org.paybridge.domain.constant.PaymentMethodType;
import org.paybridge.dto.request.PaymentMethodRequest;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.repository.PaymentMethodRepository;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

@ExtendWith(MockitoExtension.class)
class PaymentMethodServiceTest {

    @Mock
    private PaymentMethodRepository paymentMethodRepository;

    @Mock
    private UserService userService;

    @InjectMocks
    private PaymentMethodService paymentMethodService;

    private User buildUser() {
        return User.builder().email("test@example.com").name("홍길동").password("encoded").build();
    }

    private PaymentMethod buildPaymentMethod(Boolean isDefault) {
        return PaymentMethod.builder()
                .type(PaymentMethodType.CARD)
                .gatewayProvider(PaymentGatewayProvider.TOSS)
                .maskedNumber("************1234")
                .isDefault(isDefault)
                .build();
    }

    @Test
    void findById_존재하는_결제수단이면_반환한다() {
        // Arrange
        PaymentMethod paymentMethod = buildPaymentMethod(false);
        given(paymentMethodRepository.findById(1L)).willReturn(Optional.of(paymentMethod));

        // Act
        PaymentMethod result = paymentMethodService.findById(1L);

        // Assert
        assertThat(result.getType()).isEqualTo(PaymentMethodType.CARD);
    }

    @Test
    void findById_존재하지_않는_결제수단이면_예외가_발생한다() {
        // Arrange
        given(paymentMethodRepository.findById(1L)).willReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> paymentMethodService.findById(1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PAYMENT_METHOD_NOT_FOUND);
    }

    @Test
    void register_기본_결제수단으로_등록시_기존_기본이_해제된다() {
        // Arrange
        User user = buildUser();
        PaymentMethodRequest request = PaymentMethodRequest.builder()
                .type(PaymentMethodType.CARD)
                .gatewayProvider(PaymentGatewayProvider.TOSS)
                .cardNumber("1234567890121234")
                .isDefault(true)
                .build();
        PaymentMethod savedPaymentMethod = buildPaymentMethod(true);

        given(userService.findById(1L)).willReturn(user);
        given(paymentMethodRepository.save(any())).willReturn(savedPaymentMethod);

        // Act
        paymentMethodService.register(1L, request);

        // Assert
        then(paymentMethodRepository).should().clearDefaultByUserId(1L);
        then(paymentMethodRepository).should().save(any());
    }

    @Test
    void register_일반_등록시_카드번호가_마스킹된다() {
        // Arrange
        User user = buildUser();
        PaymentMethodRequest request = PaymentMethodRequest.builder()
                .type(PaymentMethodType.CARD)
                .gatewayProvider(PaymentGatewayProvider.TOSS)
                .cardNumber("1234567890121234")
                .isDefault(false)
                .build();
        PaymentMethod savedPaymentMethod = PaymentMethod.builder()
                .type(PaymentMethodType.CARD)
                .gatewayProvider(PaymentGatewayProvider.TOSS)
                .maskedNumber("************1234")
                .isDefault(false)
                .build();

        given(userService.findById(1L)).willReturn(user);
        given(paymentMethodRepository.save(any())).willReturn(savedPaymentMethod);

        // Act
        PaymentMethod result = paymentMethodService.register(1L, request);

        // Assert
        assertThat(result.getMaskedNumber()).isEqualTo("************1234");
    }

    @Test
    void register_BANK_TRANSFER_타입_등록시_계좌번호가_마스킹된다() {
        // Arrange
        User user = buildUser();
        PaymentMethodRequest request = PaymentMethodRequest.builder()
                .type(PaymentMethodType.BANK_TRANSFER)
                .gatewayProvider(PaymentGatewayProvider.TOSS)
                .bankCode("004")
                .accountNumber("110123456789")
                .isDefault(false)
                .build();
        PaymentMethod savedPaymentMethod = PaymentMethod.builder()
                .type(PaymentMethodType.BANK_TRANSFER)
                .gatewayProvider(PaymentGatewayProvider.TOSS)
                .maskedNumber("********6789")
                .bankCode("004")
                .isDefault(false)
                .build();

        given(userService.findById(1L)).willReturn(user);
        given(paymentMethodRepository.save(any())).willReturn(savedPaymentMethod);

        // Act
        paymentMethodService.register(1L, request);

        // Assert
        ArgumentCaptor<PaymentMethod> captor = ArgumentCaptor.forClass(PaymentMethod.class);
        then(paymentMethodRepository).should().save(captor.capture());
        assertThat(captor.getValue().getMaskedNumber()).isEqualTo("********6789");
    }

    @Test
    void setDefault_소유자이면_기존_기본이_해제되고_새_기본이_설정된다() {
        // Arrange
        User user = User.builder().id(1L).email("test@example.com").name("홍길동").password("encoded").build();
        PaymentMethod newDefault = PaymentMethod.builder()
                .type(PaymentMethodType.CARD)
                .gatewayProvider(PaymentGatewayProvider.TOSS)
                .maskedNumber("************5678")
                .isDefault(false)
                .user(user)
                .build();

        given(paymentMethodRepository.findByIdWithUser(2L)).willReturn(Optional.of(newDefault));

        // Act
        paymentMethodService.setDefault(1L, 2L);

        // Assert
        then(paymentMethodRepository).should().clearDefaultByUserId(1L);
        assertThat(newDefault.isDefault()).isTrue();
    }

    @Test
    void setDefault_소유자가_아니면_예외가_발생한다() {
        // Arrange
        User owner = User.builder().id(2L).email("owner@example.com").name("소유자").password("encoded").build();
        PaymentMethod paymentMethod = PaymentMethod.builder()
                .type(PaymentMethodType.CARD)
                .gatewayProvider(PaymentGatewayProvider.TOSS)
                .maskedNumber("************5678")
                .isDefault(false)
                .user(owner)
                .build();

        given(paymentMethodRepository.findByIdWithUser(1L)).willReturn(Optional.of(paymentMethod));

        // Act & Assert
        assertThatThrownBy(() -> paymentMethodService.setDefault(1L, 1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCESS_DENIED);
    }

    @Test
    void delete_소유자이면_결제수단이_삭제된다() {
        // Arrange
        User user = User.builder()
                .id(1L)
                .email("test@example.com")
                .name("홍길동")
                .password("encoded")
                .build();
        PaymentMethod paymentMethod = PaymentMethod.builder()
                .type(PaymentMethodType.CARD)
                .gatewayProvider(PaymentGatewayProvider.TOSS)
                .maskedNumber("************1234")
                .isDefault(false)
                .user(user)
                .build();
        given(paymentMethodRepository.findByIdWithUser(1L)).willReturn(Optional.of(paymentMethod));

        // Act
        paymentMethodService.delete(1L, 1L);

        // Assert
        then(paymentMethodRepository).should().delete(paymentMethod);
    }

    @Test
    void delete_소유자가_아니면_예외가_발생한다() {
        // Arrange
        User owner = User.builder()
                .id(2L)
                .email("owner@example.com")
                .name("소유자")
                .password("encoded")
                .build();
        PaymentMethod paymentMethod = PaymentMethod.builder()
                .type(PaymentMethodType.CARD)
                .gatewayProvider(PaymentGatewayProvider.TOSS)
                .maskedNumber("************1234")
                .isDefault(false)
                .user(owner)
                .build();
        given(paymentMethodRepository.findByIdWithUser(1L)).willReturn(Optional.of(paymentMethod));

        // Act & Assert
        assertThatThrownBy(() -> paymentMethodService.delete(1L, 1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCESS_DENIED);
    }

    @Test
    void register_CARD_타입에_카드번호_없으면_예외가_발생한다() {
        // Arrange
        PaymentMethodRequest request = PaymentMethodRequest.builder()
                .type(PaymentMethodType.CARD)
                .gatewayProvider(PaymentGatewayProvider.TOSS)
                .isDefault(false)
                .build();

        // Act & Assert
        assertThatThrownBy(() -> paymentMethodService.register(1L, request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_INPUT);
    }

    @Test
    void register_BANK_TRANSFER_타입에_계좌정보_없으면_예외가_발생한다() {
        // Arrange
        PaymentMethodRequest request = PaymentMethodRequest.builder()
                .type(PaymentMethodType.BANK_TRANSFER)
                .gatewayProvider(PaymentGatewayProvider.TOSS)
                .bankCode("004")
                .isDefault(false)
                .build();

        // Act & Assert
        assertThatThrownBy(() -> paymentMethodService.register(1L, request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_INPUT);
    }

    @Test
    void register_VIRTUAL_ACCOUNT_타입에_은행코드_없으면_예외가_발생한다() {
        // Arrange
        PaymentMethodRequest request = PaymentMethodRequest.builder()
                .type(PaymentMethodType.VIRTUAL_ACCOUNT)
                .gatewayProvider(PaymentGatewayProvider.TOSS)
                .isDefault(false)
                .build();

        // Act & Assert
        assertThatThrownBy(() -> paymentMethodService.register(1L, request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_INPUT);
    }

    @Test
    void findAllByUserId_사용자의_결제수단_목록을_반환한다() {
        // Arrange
        List<PaymentMethod> paymentMethods = List.of(buildPaymentMethod(true), buildPaymentMethod(false));
        given(paymentMethodRepository.findByUserId(1L)).willReturn(paymentMethods);

        // Act
        List<PaymentMethod> result = paymentMethodService.findAllByUserId(1L);

        // Assert
        assertThat(result).hasSize(2);
    }
}
