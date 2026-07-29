package org.paybridge.gateway.nice;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.paybridge.domain.Payment;
import org.paybridge.domain.constant.PaymentGatewayProvider;
import org.paybridge.exception.BusinessException;
import org.paybridge.gateway.GatewayConstants;
import org.paybridge.gateway.PaymentGateway;
import org.paybridge.gateway.PaymentGatewayResult;
import org.paybridge.gateway.nice.dto.NicePayApproveRequest;
import org.paybridge.gateway.nice.dto.NicePayApproveResponse;
import org.paybridge.gateway.nice.dto.NicePayCancelRequest;
import org.paybridge.gateway.nice.dto.NicePayCancelResponse;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class NicePayAdapter implements PaymentGateway {

    private final NicePayClient nicePayClient;

    @Override
    public PaymentGatewayResult charge(Payment payment) {
        log.debug("Charging via NICE paymentKey={} amount={}", payment.getGatewayPaymentKey(), payment.getAmount());
        try {
            NicePayApproveRequest request = NicePayApproveRequest.builder()
                    .amount(payment.getAmount())
                    .build();

            NicePayApproveResponse response = nicePayClient.approve(
                    payment.getGatewayPaymentKey(), request);
            log.info("Charge successful via NICE transactionId={}", response.getTid());
            return PaymentGatewayResult.success(response.getTid());
        } catch (BusinessException e) {
            log.warn("Charge failed via NICE errorCode={}", e.getErrorCode().name());
            return PaymentGatewayResult.failure(e.getErrorCode().name(), e.getErrorCode().getMessage());
        } catch (Exception e) {
            log.warn("Charge unavailable via NICE", e);
            return PaymentGatewayResult.transientFailure(GatewayConstants.GATEWAY_UNAVAILABLE, "결제 게이트웨이에 연결할 수 없습니다.");
        }
    }

    @Override
    public PaymentGatewayResult cancel(Payment payment) {
        log.debug("Cancelling via NICE paymentKey={}", payment.getGatewayPaymentKey());
        try {
            NicePayCancelRequest request = NicePayCancelRequest.builder()
                    .reason(GatewayConstants.DEFAULT_CANCEL_REASON)
                    .cancelAmt(payment.getAmount())
                    .build();

            NicePayCancelResponse response = nicePayClient.cancel(
                    payment.getGatewayPaymentKey(), request);
            log.info("Cancel successful via NICE transactionId={}", response.getTid());
            return PaymentGatewayResult.success(response.getTid());
        } catch (BusinessException e) {
            log.warn("Cancel failed via NICE errorCode={}", e.getErrorCode().name());
            return PaymentGatewayResult.failure(e.getErrorCode().name(), e.getErrorCode().getMessage());
        } catch (Exception e) {
            log.warn("Cancel unavailable via NICE", e);
            return PaymentGatewayResult.failure(GatewayConstants.GATEWAY_UNAVAILABLE, "결제 게이트웨이에 연결할 수 없습니다.");
        }
    }

    @Override
    public boolean supports(PaymentGatewayProvider provider) {
        return provider == PaymentGatewayProvider.NICE;
    }
}
