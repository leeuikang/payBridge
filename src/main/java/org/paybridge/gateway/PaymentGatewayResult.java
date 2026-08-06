package org.paybridge.gateway;

import lombok.Getter;

@Getter
public class PaymentGatewayResult {

    private final boolean success;
    private final String cancelReferenceId;
    private final String gatewayTransactionId;
    private final String message;
    private final String errorCode;
    private final boolean transientError;

    private PaymentGatewayResult(boolean success, String cancelReferenceId, String gatewayTransactionId,
                                  String message, String errorCode, boolean transientError) {
        this.success = success;
        this.cancelReferenceId = cancelReferenceId;
        this.gatewayTransactionId = gatewayTransactionId;
        this.message = message;
        this.errorCode = errorCode;
        this.transientError = transientError;
    }

    /** 취소 시 필요한 식별자와 PG의 canonical 거래ID가 같은 PG사(TOSS/KAKAO/NICE)용. */
    public static PaymentGatewayResult success(String gatewayTransactionId) {
        return new PaymentGatewayResult(true, gatewayTransactionId, gatewayTransactionId, null, null, false);
    }

    /**
     * 취소 시 필요한 식별자와 PG의 canonical 거래ID가 다른 PG사(NAVER/PAYCO)용.
     * cancelReferenceId — Payment.gatewayPaymentKey에 반영되어 이후 cancel() 호출에 그대로 사용됨.
     * gatewayTransactionId — 표시/대사(reconciliation) 전용, cancel() 호출에는 사용되지 않음.
     */
    public static PaymentGatewayResult success(String cancelReferenceId, String gatewayTransactionId) {
        return new PaymentGatewayResult(true, cancelReferenceId, gatewayTransactionId, null, null, false);
    }

    /** 명확한 실패 (카드 거절, 한도 초과 등) — FAILED 상태로 기록 */
    public static PaymentGatewayResult failure(String errorCode, String message) {
        return new PaymentGatewayResult(false, null, null, message, errorCode, false);
    }

    /** 일시적 오류 (타임아웃, 연결 불가 등) — PG 처리 여부 불명확, PROCESSING 유지 */
    public static PaymentGatewayResult transientFailure(String errorCode, String message) {
        return new PaymentGatewayResult(false, null, null, message, errorCode, true);
    }
}
