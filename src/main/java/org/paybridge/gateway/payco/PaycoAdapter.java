package org.paybridge.gateway.payco;

import lombok.RequiredArgsConstructor;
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

@Component
@RequiredArgsConstructor
public class PaycoAdapter implements PaymentGateway {

    private final PaycoClient paycoClient;

    @Override
    public PaymentGatewayResult charge(Payment payment) {
        try {
            PaycoApproveRequest request = PaycoApproveRequest.builder()
                    .orderNo(payment.getGatewayPaymentKey())
                    .totalAmt(payment.getAmount())
                    .taxableAmt(payment.getAmount() - GatewayConstants.DEFAULT_TAX_FREE_AMOUNT)
                    .taxFreeAmt(GatewayConstants.DEFAULT_TAX_FREE_AMOUNT)
                    .build();

            PaycoApproveResponse response = paycoClient.approve(request);
            return PaymentGatewayResult.success(response.getPaySeqNo());
        } catch (BusinessException e) {
            return PaymentGatewayResult.failure(e.getErrorCode().name(), e.getErrorCode().getMessage());
        } catch (Exception e) {
            return PaymentGatewayResult.failure(GatewayConstants.GATEWAY_UNAVAILABLE, "결제 게이트웨이에 연결할 수 없습니다.");
        }
    }

    @Override
    public PaymentGatewayResult cancel(Payment payment) {
        try {
            PaycoCancelRequest request = PaycoCancelRequest.builder()
                    .orderNo(payment.getGatewayPaymentKey())
                    .cancelAmt(payment.getAmount())
                    .cancelMsg(GatewayConstants.DEFAULT_CANCEL_REASON)
                    .build();

            PaycoCancelResponse response = paycoClient.cancel(request);
            return PaymentGatewayResult.success(response.getCancelSeqNo());
        } catch (BusinessException e) {
            return PaymentGatewayResult.failure(e.getErrorCode().name(), e.getErrorCode().getMessage());
        } catch (Exception e) {
            return PaymentGatewayResult.failure(GatewayConstants.GATEWAY_UNAVAILABLE, "결제 게이트웨이에 연결할 수 없습니다.");
        }
    }

    @Override
    public boolean supports(PaymentGatewayProvider provider) {
        return provider == PaymentGatewayProvider.PAYCO;
    }
}
