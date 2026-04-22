package org.paybridge.gateway.toss;

import lombok.RequiredArgsConstructor;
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

@Component
@RequiredArgsConstructor
public class TossPaymentsAdapter implements PaymentGateway {

    private final TossPaymentsClient tossPaymentsClient;

    @Override
    public PaymentGatewayResult charge(Payment payment) {
        try {
            TossPaymentConfirmRequest request = TossPaymentConfirmRequest.builder()
                    .paymentKey(payment.getGatewayPaymentKey())
                    .orderId(String.valueOf(payment.getOrder().getId()))
                    .amount(payment.getAmount())
                    .build();

            TossPaymentConfirmResponse response = tossPaymentsClient.confirm(request);
            return PaymentGatewayResult.success(response.getPaymentKey());
        } catch (BusinessException e) {
            return PaymentGatewayResult.failure(e.getErrorCode().name(), e.getErrorCode().getMessage());
        } catch (Exception e) {
            return PaymentGatewayResult.failure(GatewayConstants.GATEWAY_UNAVAILABLE, "결제 게이트웨이에 연결할 수 없습니다.");
        }
    }

    @Override
    public PaymentGatewayResult cancel(Payment payment) {
        try {
            TossCancelRequest request = TossCancelRequest.builder()
                    .cancelReason(GatewayConstants.DEFAULT_CANCEL_REASON)
                    .build();

            TossCancelResponse response = tossPaymentsClient.cancel(
                    payment.getGatewayPaymentKey(), request);
            return PaymentGatewayResult.success(response.getPaymentKey());
        } catch (BusinessException e) {
            return PaymentGatewayResult.failure(e.getErrorCode().name(), e.getErrorCode().getMessage());
        } catch (Exception e) {
            return PaymentGatewayResult.failure(GatewayConstants.GATEWAY_UNAVAILABLE, "결제 게이트웨이에 연결할 수 없습니다.");
        }
    }

    @Override
    public boolean supports(PaymentGatewayProvider provider) {
        return provider == PaymentGatewayProvider.TOSS;
    }
}
