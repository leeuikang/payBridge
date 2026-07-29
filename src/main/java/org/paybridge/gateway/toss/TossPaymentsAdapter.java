package org.paybridge.gateway.toss;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.paybridge.domain.Payment;
import org.paybridge.domain.constant.PaymentGatewayProvider;
import org.paybridge.exception.BusinessException;
import org.paybridge.gateway.GatewayConstants;
import org.paybridge.gateway.PaymentGateway;
import org.paybridge.gateway.PaymentGatewayResult;
import org.paybridge.gateway.toss.dto.TossCancelRequest;
import org.paybridge.gateway.toss.dto.TossCancelResponse;
import org.paybridge.gateway.toss.dto.TossPaymentConfirmRequest;
import org.paybridge.gateway.toss.dto.TossPaymentConfirmResponse;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class TossPaymentsAdapter implements PaymentGateway {

    private final TossPaymentsClient tossPaymentsClient;

    @Override
    public PaymentGatewayResult charge(Payment payment) {
        log.debug("Charging via TOSS paymentKey={} amount={}", payment.getGatewayPaymentKey(), payment.getAmount());
        try {
            TossPaymentConfirmRequest request = TossPaymentConfirmRequest.builder()
                    .paymentKey(payment.getGatewayPaymentKey())
                    .orderId(String.valueOf(payment.getOrder().getId()))
                    .amount(payment.getAmount())
                    .build();

            TossPaymentConfirmResponse response = tossPaymentsClient.confirm(request);
            log.info("Charge successful via TOSS transactionId={}", response.getPaymentKey());
            return PaymentGatewayResult.success(response.getPaymentKey());
        } catch (BusinessException e) {
            log.warn("Charge failed via TOSS errorCode={}", e.getErrorCode().name());
            return PaymentGatewayResult.failure(e.getErrorCode().name(), e.getErrorCode().getMessage());
        } catch (Exception e) {
            log.warn("Charge unavailable via TOSS", e);
            return PaymentGatewayResult.transientFailure(GatewayConstants.GATEWAY_UNAVAILABLE, "결제 게이트웨이에 연결할 수 없습니다.");
        }
    }

    @Override
    public PaymentGatewayResult cancel(Payment payment) {
        log.debug("Cancelling via TOSS paymentKey={}", payment.getGatewayPaymentKey());
        try {
            TossCancelRequest request = TossCancelRequest.builder()
                    .cancelReason(GatewayConstants.DEFAULT_CANCEL_REASON)
                    .build();

            TossCancelResponse response = tossPaymentsClient.cancel(
                    payment.getGatewayPaymentKey(), request);
            log.info("Cancel successful via TOSS transactionId={}", response.getPaymentKey());
            return PaymentGatewayResult.success(response.getPaymentKey());
        } catch (BusinessException e) {
            log.warn("Cancel failed via TOSS errorCode={}", e.getErrorCode().name());
            return PaymentGatewayResult.failure(e.getErrorCode().name(), e.getErrorCode().getMessage());
        } catch (Exception e) {
            log.warn("Cancel unavailable via TOSS", e);
            return PaymentGatewayResult.failure(GatewayConstants.GATEWAY_UNAVAILABLE, "결제 게이트웨이에 연결할 수 없습니다.");
        }
    }

    @Override
    public boolean supports(PaymentGatewayProvider provider) {
        return provider == PaymentGatewayProvider.TOSS;
    }
}
