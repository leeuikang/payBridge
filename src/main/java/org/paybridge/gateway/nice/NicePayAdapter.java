package org.paybridge.gateway.nice;

import lombok.RequiredArgsConstructor;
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

@Component
@RequiredArgsConstructor
public class NicePayAdapter implements PaymentGateway {

    private final NicePayClient nicePayClient;

    @Override
    public PaymentGatewayResult charge(Payment payment) {
        try {
            NicePayApproveRequest request = NicePayApproveRequest.builder()
                    .amount(payment.getAmount())
                    .build();

            NicePayApproveResponse response = nicePayClient.approve(
                    payment.getGatewayPaymentKey(), request);
            return PaymentGatewayResult.success(response.getTid());
        } catch (BusinessException e) {
            return PaymentGatewayResult.failure(e.getErrorCode().name(), e.getErrorCode().getMessage());
        } catch (Exception e) {
            return PaymentGatewayResult.failure(GatewayConstants.GATEWAY_UNAVAILABLE, "결제 게이트웨이에 연결할 수 없습니다.");
        }
    }

    @Override
    public PaymentGatewayResult cancel(Payment payment) {
        try {
            NicePayCancelRequest request = NicePayCancelRequest.builder()
                    .reason(GatewayConstants.DEFAULT_CANCEL_REASON)
                    .cancelAmt(payment.getAmount())
                    .build();

            NicePayCancelResponse response = nicePayClient.cancel(
                    payment.getGatewayPaymentKey(), request);
            return PaymentGatewayResult.success(response.getTid());
        } catch (BusinessException e) {
            return PaymentGatewayResult.failure(e.getErrorCode().name(), e.getErrorCode().getMessage());
        } catch (Exception e) {
            return PaymentGatewayResult.failure(GatewayConstants.GATEWAY_UNAVAILABLE, "결제 게이트웨이에 연결할 수 없습니다.");
        }
    }

    @Override
    public boolean supports(PaymentGatewayProvider provider) {
        return provider == PaymentGatewayProvider.NICE;
    }
}
