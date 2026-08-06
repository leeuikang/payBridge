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
        validateTypeSpecificFields(request);
        User user = userService.findById(userId);

        boolean isDefault = Boolean.TRUE.equals(request.getIsDefault());

        if (isDefault) {
            paymentMethodRepository.clearDefaultByUserId(userId);
        }

        PaymentMethod saved = paymentMethodRepository.save(PaymentMethod.builder()
                .user(user)
                .type(request.getType())
                .gatewayProvider(request.getGatewayProvider())
                .maskedNumber(resolveMaskedNumber(request))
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

        paymentMethodRepository.clearDefaultByUserId(userId);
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

    private void validateTypeSpecificFields(PaymentMethodRequest request) {
        switch (request.getType()) {
            case CARD -> {
                if (request.getCardNumber() == null || request.getCardNumber().isBlank()) {
                    throw new BusinessException(ErrorCode.INVALID_INPUT);
                }
            }
            case BANK_TRANSFER -> {
                if (request.getBankCode() == null || request.getBankCode().isBlank() ||
                        request.getAccountNumber() == null || request.getAccountNumber().isBlank()) {
                    throw new BusinessException(ErrorCode.INVALID_INPUT);
                }
            }
            case VIRTUAL_ACCOUNT -> {
                if (request.getBankCode() == null || request.getBankCode().isBlank()) {
                    throw new BusinessException(ErrorCode.INVALID_INPUT);
                }
            }
            default -> { }
        }
    }

    private String resolveMaskedNumber(PaymentMethodRequest request) {
        String number = request.getCardNumber() != null ? request.getCardNumber() : request.getAccountNumber();
        return number != null ? maskNumber(number) : null;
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
