package org.paybridge.gateway.kakao;

import lombok.RequiredArgsConstructor;
import org.paybridge.domain.Payment;
import org.paybridge.domain.constant.PaymentGatewayProvider;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.gateway.GatewayConstants;
import org.paybridge.gateway.PaymentGateway;
import org.paybridge.gateway.PaymentGatewayResult;
import org.paybridge.gateway.kakao.dto.KakaoCancelRequest;
import org.paybridge.gateway.kakao.dto.KakaoCancelResponse;
import org.paybridge.gateway.kakao.dto.KakaoPayApproveRequest;
import org.paybridge.gateway.kakao.dto.KakaoPayApproveResponse;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class KakaoPayAdapter implements PaymentGateway {

    private final KakaoPayClient kakaoPayClient;

    @Override
    public PaymentGatewayResult charge(Payment payment) {
        try {
            String[] parts = splitGatewayKey(payment.getGatewayPaymentKey());
            String tid = parts[0];
            String pgToken = parts[1];

            KakaoPayApproveRequest request = KakaoPayApproveRequest.builder()
                    .tid(tid)
                    .partnerOrderId(String.valueOf(payment.getOrder().getId()))
                    .partnerUserId(String.valueOf(payment.getPaymentMethod().getUser().getId()))
                    .pgToken(pgToken)
                    .build();

            KakaoPayApproveResponse response = kakaoPayClient.approve(request);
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
            String tid = extractTid(payment.getGatewayPaymentKey());

            KakaoCancelRequest request = KakaoCancelRequest.builder()
                    .tid(tid)
                    .cancelAmount(payment.getAmount())
                    .cancelTaxFreeAmount(GatewayConstants.DEFAULT_TAX_FREE_AMOUNT)
                    .build();

            KakaoCancelResponse response = kakaoPayClient.cancel(request);
            return PaymentGatewayResult.success(response.getTid());
        } catch (BusinessException e) {
            return PaymentGatewayResult.failure(e.getErrorCode().name(), e.getErrorCode().getMessage());
        } catch (Exception e) {
            return PaymentGatewayResult.failure(GatewayConstants.GATEWAY_UNAVAILABLE, "결제 게이트웨이에 연결할 수 없습니다.");
        }
    }

    @Override
    public boolean supports(PaymentGatewayProvider provider) {
        return provider == PaymentGatewayProvider.KAKAO;
    }

    // gatewayPaymentKey format: "{tid}:{pg_token}"
    private String[] splitGatewayKey(String gatewayPaymentKey) {
        String[] parts = gatewayPaymentKey.split(":", 2);
        if (parts.length != 2) {
            throw new BusinessException(ErrorCode.PAYMENT_GATEWAY_ERROR);
        }
        return parts;
    }

    private String extractTid(String gatewayPaymentKey) {
        return gatewayPaymentKey.split(":", 2)[0];
    }
}
