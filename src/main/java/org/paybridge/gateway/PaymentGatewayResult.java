package org.paybridge.gateway;

import lombok.Getter;

@Getter
public class PaymentGatewayResult {

    private final boolean success;
    private final String gatewayTransactionId;
    private final String message;
    private final String errorCode;
    private final boolean transientError;

    private PaymentGatewayResult(boolean success, String gatewayTransactionId,
                                  String message, String errorCode, boolean transientError) {
        this.success = success;
        this.gatewayTransactionId = gatewayTransactionId;
        this.message = message;
        this.errorCode = errorCode;
        this.transientError = transientError;
    }

    public static PaymentGatewayResult success(String gatewayTransactionId) {
        return new PaymentGatewayResult(true, gatewayTransactionId, null, null, false);
    }

    /** 명확한 실패 (카드 거절, 한도 초과 등) — FAILED 상태로 기록 */
    public static PaymentGatewayResult failure(String errorCode, String message) {
        return new PaymentGatewayResult(false, null, message, errorCode, false);
    }

    /** 일시적 오류 (타임아웃, 연결 불가 등) — PG 처리 여부 불명확, PROCESSING 유지 */
    public static PaymentGatewayResult transientFailure(String errorCode, String message) {
        return new PaymentGatewayResult(false, null, message, errorCode, true);
    }
}
