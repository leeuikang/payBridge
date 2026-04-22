package org.paybridge.gateway;

import lombok.Getter;

@Getter
public class PaymentGatewayResult {

    private final boolean success;
    private final String gatewayTransactionId;
    private final String message;
    private final String errorCode;

    private PaymentGatewayResult(boolean success, String gatewayTransactionId, String message, String errorCode) {
        this.success = success;
        this.gatewayTransactionId = gatewayTransactionId;
        this.message = message;
        this.errorCode = errorCode;
    }

    public static PaymentGatewayResult success(String gatewayTransactionId) {
        return new PaymentGatewayResult(true, gatewayTransactionId, null, null);
    }

    public static PaymentGatewayResult failure(String errorCode, String message) {
        return new PaymentGatewayResult(false, null, message, errorCode);
    }
}
