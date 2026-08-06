package org.paybridge.gateway.naver;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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

@Slf4j
@Component
@RequiredArgsConstructor
public class NaverPayAdapter implements PaymentGateway {

    private final NaverPayClient naverPayClient;

    @Override
    public PaymentGatewayResult charge(Payment payment) {
        log.debug("Charging via NAVER paymentKey={} amount={}", payment.getGatewayPaymentKey(), payment.getAmount());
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
            log.info("Charge successful via NAVER transactionId={}", response.getPayHistId());
            // cancel()은 승인 때 쓴 원본 paymentId를 그대로 요구하므로 gatewayPaymentKey는 갱신하지 않는다.
            // payHistId는 표시/대사(reconciliation) 전용 canonical 거래ID로만 사용한다.
            return PaymentGatewayResult.success(payment.getGatewayPaymentKey(), response.getPayHistId());
        } catch (BusinessException e) {
            log.warn("Charge failed via NAVER errorCode={}", e.getErrorCode().name());
            return PaymentGatewayResult.failure(e.getErrorCode().name(), e.getErrorCode().getMessage());
        } catch (Exception e) {
            log.warn("Charge unavailable via NAVER", e);
            return PaymentGatewayResult.transientFailure(GatewayConstants.GATEWAY_UNAVAILABLE, "결제 게이트웨이에 연결할 수 없습니다.");
        }
    }

    @Override
    public PaymentGatewayResult cancel(Payment payment) {
        log.debug("Cancelling via NAVER paymentKey={}", payment.getGatewayPaymentKey());
        try {
            NaverPayCancelRequest request = NaverPayCancelRequest.builder()
                    .paymentId(payment.getGatewayPaymentKey())
                    .cancelAmount(payment.getAmount())
                    .taxScopeAmount(payment.getAmount())
                    .taxExScopeAmount(GatewayConstants.DEFAULT_TAX_FREE_AMOUNT)
                    .cancelReason(GatewayConstants.DEFAULT_CANCEL_REASON)
                    .build();

            NaverPayCancelResponse response = naverPayClient.cancel(request);
            log.info("Cancel successful via NAVER transactionId={}", response.getCancelHistId());
            return PaymentGatewayResult.success(response.getCancelHistId());
        } catch (BusinessException e) {
            log.warn("Cancel failed via NAVER errorCode={}", e.getErrorCode().name());
            return PaymentGatewayResult.failure(e.getErrorCode().name(), e.getErrorCode().getMessage());
        } catch (Exception e) {
            log.warn("Cancel unavailable via NAVER", e);
            return PaymentGatewayResult.failure(GatewayConstants.GATEWAY_UNAVAILABLE, "결제 게이트웨이에 연결할 수 없습니다.");
        }
    }

    @Override
    public boolean supports(PaymentGatewayProvider provider) {
        return provider == PaymentGatewayProvider.NAVER;
    }
}
