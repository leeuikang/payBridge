package org.paybridge.gateway.naver;

import lombok.RequiredArgsConstructor;
import org.paybridge.domain.Payment;
import org.paybridge.domain.constant.PaymentGatewayProvider;
import org.paybridge.exception.BusinessException;
import org.paybridge.gateway.GatewayConstants;
import org.paybridge.gateway.PaymentGateway;
import org.paybridge.gateway.PaymentGatewayResult;
import org.paybridge.gateway.naver.dto.NaverPayApproveRequest;
import org.paybridge.gateway.naver.dto.NaverPayApproveResponse;
import org.paybridge.gateway.naver.dto.NaverPayCancelRequest;
import org.paybridge.gateway.naver.dto.NaverPayCancelResponse;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class NaverPayAdapter implements PaymentGateway {

    private final NaverPayClient naverPayClient;

    @Override
    public PaymentGatewayResult charge(Payment payment) {
        try {
            NaverPayApproveRequest request = NaverPayApproveRequest.builder()
                    .paymentId(payment.getGatewayPaymentKey())
                    .merchantPayKey(String.valueOf(payment.getOrder().getId()))
                    .merchantUserKey(String.valueOf(payment.getPaymentMethod().getUser().getId()))
                    .totalPayAmount(payment.getAmount())
                    .taxScopeAmount(payment.getAmount())
                    .taxExScopeAmount(GatewayConstants.DEFAULT_TAX_FREE_AMOUNT)
                    .build();

            NaverPayApproveResponse response = naverPayClient.approve(request);
            return PaymentGatewayResult.success(response.getPayHistId());
        } catch (BusinessException e) {
            return PaymentGatewayResult.failure(e.getErrorCode().name(), e.getErrorCode().getMessage());
        } catch (Exception e) {
            return PaymentGatewayResult.failure(GatewayConstants.GATEWAY_UNAVAILABLE, "결제 게이트웨이에 연결할 수 없습니다.");
        }
    }

    @Override
    public PaymentGatewayResult cancel(Payment payment) {
        try {
            NaverPayCancelRequest request = NaverPayCancelRequest.builder()
                    .paymentId(payment.getGatewayPaymentKey())
                    .cancelAmount(payment.getAmount())
                    .taxScopeAmount(payment.getAmount())
                    .taxExScopeAmount(GatewayConstants.DEFAULT_TAX_FREE_AMOUNT)
                    .cancelReason(GatewayConstants.DEFAULT_CANCEL_REASON)
                    .build();

            NaverPayCancelResponse response = naverPayClient.cancel(request);
            return PaymentGatewayResult.success(response.getCancelHistId());
        } catch (BusinessException e) {
            return PaymentGatewayResult.failure(e.getErrorCode().name(), e.getErrorCode().getMessage());
        } catch (Exception e) {
            return PaymentGatewayResult.failure(GatewayConstants.GATEWAY_UNAVAILABLE, "결제 게이트웨이에 연결할 수 없습니다.");
        }
    }

    @Override
    public boolean supports(PaymentGatewayProvider provider) {
        return provider == PaymentGatewayProvider.NAVER;
    }
}
