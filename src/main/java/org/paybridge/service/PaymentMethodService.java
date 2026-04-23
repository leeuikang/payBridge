package org.paybridge.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.paybridge.domain.PaymentMethod;
import org.paybridge.domain.User;
import org.paybridge.dto.request.PaymentMethodRequest;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.repository.PaymentMethodRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentMethodService {

    private final PaymentMethodRepository paymentMethodRepository;
    private final UserService userService;

    @Transactional(readOnly = true)
    public PaymentMethod findById(Long paymentMethodId) {
        return paymentMethodRepository.findById(paymentMethodId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PAYMENT_METHOD_NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public List<PaymentMethod> findAllByUserId(Long userId) {
        return paymentMethodRepository.findByUserId(userId);
    }

    @Transactional
    public PaymentMethod register(Long userId, PaymentMethodRequest request) {
        User user = userService.findById(userId);

        boolean isDefault = Boolean.TRUE.equals(request.getIsDefault());

        if (isDefault) {
            paymentMethodRepository.findByUserIdAndIsDefault(userId, true)
                    .ifPresent(PaymentMethod::unmarkAsDefault);
        }

        PaymentMethod saved = paymentMethodRepository.save(PaymentMethod.builder()
                .user(user)
                .type(request.getType())
                .gatewayProvider(request.getGatewayProvider())
                .maskedNumber(request.getCardNumber() != null ? maskNumber(request.getCardNumber()) : null)
                .bankCode(request.getBankCode())
                .isDefault(isDefault)
                .build());
        log.info("PaymentMethod registered paymentMethodId={} userId={} provider={}", saved.getId(), userId, request.getGatewayProvider());
        return saved;
    }

    @Transactional
    public void setDefault(Long userId, Long paymentMethodId) {
        PaymentMethod paymentMethod = findByIdWithUser(paymentMethodId);
        if (!paymentMethod.getUser().getId().equals(userId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }

        paymentMethodRepository.findByUserIdAndIsDefault(userId, true)
                .ifPresent(PaymentMethod::unmarkAsDefault);

        paymentMethod.markAsDefault();
        log.info("PaymentMethod set as default paymentMethodId={} userId={}", paymentMethodId, userId);
    }

    @Transactional
    public void delete(Long userId, Long paymentMethodId) {
        PaymentMethod paymentMethod = findByIdWithUser(paymentMethodId);
        if (!paymentMethod.getUser().getId().equals(userId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        paymentMethodRepository.delete(paymentMethod);
        log.info("PaymentMethod deleted paymentMethodId={} userId={}", paymentMethodId, userId);
    }

    private PaymentMethod findByIdWithUser(Long paymentMethodId) {
        return paymentMethodRepository.findByIdWithUser(paymentMethodId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PAYMENT_METHOD_NOT_FOUND));
    }

    private String maskNumber(String number) {
        if (number.length() < 4) {
            return number;
        }
        return "*".repeat(number.length() - 4) + number.substring(number.length() - 4);
    }
}
