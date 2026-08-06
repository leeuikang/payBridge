package org.paybridge.gateway.payco;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.paybridge.domain.Payment;
import org.paybridge.domain.constant.PaymentGatewayProvider;
import org.paybridge.exception.BusinessException;
import org.paybridge.gateway.GatewayConstants;
import org.paybridge.gateway.PaymentGateway;
import org.paybridge.gateway.PaymentGatewayResult;
import org.paybridge.gateway.payco.dto.PaycoApproveRequest;
import org.paybridge.gateway.payco.dto.PaycoApproveResponse;
import org.paybridge.gateway.payco.dto.PaycoCancelRequest;
import org.paybridge.gateway.payco.dto.PaycoCancelResponse;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaycoAdapter implements PaymentGateway {

    private final PaycoClient paycoClient;

    @Override
    public PaymentGatewayResult charge(Payment payment) {
        log.debug("Charging via PAYCO paymentKey={} amount={}", payment.getGatewayPaymentKey(), payment.getAmount());
        try {
            PaycoApproveRequest request = PaycoApproveRequest.builder()
                    .orderNo(payment.getGatewayPaymentKey())
                    .totalAmt(payment.getAmount())
                    .taxableAmt(payment.getAmount() - GatewayConstants.DEFAULT_TAX_FREE_AMOUNT)
                    .taxFreeAmt(GatewayConstants.DEFAULT_TAX_FREE_AMOUNT)
                    .build();

            PaycoApproveResponse response = paycoClient.approve(request);
            log.info("Charge successful via PAYCO transactionId={}", response.getPaySeqNo());
            // cancel()은 승인 때 쓴 원본 orderNo를 그대로 요구하므로 gatewayPaymentKey는 갱신하지 않는다.
            // paySeqNo는 표시/대사(reconciliation) 전용 canonical 거래ID로만 사용한다.
            return PaymentGatewayResult.success(payment.getGatewayPaymentKey(), response.getPaySeqNo());
        } catch (BusinessException e) {
            log.warn("Charge failed via PAYCO errorCode={}", e.getErrorCode().name());
            return PaymentGatewayResult.failure(e.getErrorCode().name(), e.getErrorCode().getMessage());
        } catch (Exception e) {
            log.warn("Charge unavailable via PAYCO", e);
            return PaymentGatewayResult.transientFailure(GatewayConstants.GATEWAY_UNAVAILABLE, "결제 게이트웨이에 연결할 수 없습니다.");
        }
    }

    @Override
    public PaymentGatewayResult cancel(Payment payment) {
        log.debug("Cancelling via PAYCO paymentKey={}", payment.getGatewayPaymentKey());
        try {
            PaycoCancelRequest request = PaycoCancelRequest.builder()
                    .orderNo(payment.getGatewayPaymentKey())
                    .cancelAmt(payment.getAmount())
                    .cancelMsg(GatewayConstants.DEFAULT_CANCEL_REASON)
                    .build();

            PaycoCancelResponse response = paycoClient.cancel(request);
            log.info("Cancel successful via PAYCO transactionId={}", response.getCancelSeqNo());
            return PaymentGatewayResult.success(response.getCancelSeqNo());
        } catch (BusinessException e) {
            log.warn("Cancel failed via PAYCO errorCode={}", e.getErrorCode().name());
            return PaymentGatewayResult.failure(e.getErrorCode().name(), e.getErrorCode().getMessage());
        } catch (Exception e) {
            log.warn("Cancel unavailable via PAYCO", e);
            return PaymentGatewayResult.failure(GatewayConstants.GATEWAY_UNAVAILABLE, "결제 게이트웨이에 연결할 수 없습니다.");
        }
    }

    @Override
    public boolean supports(PaymentGatewayProvider provider) {
        return provider == PaymentGatewayProvider.PAYCO;
    }
}
