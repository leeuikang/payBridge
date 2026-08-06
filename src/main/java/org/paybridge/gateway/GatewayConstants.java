package org.paybridge.gateway;

public final class GatewayConstants {

    private GatewayConstants() {
    }

    public static final String GATEWAY_UNAVAILABLE = "GATEWAY_UNAVAILABLE";
    public static final String DEFAULT_CANCEL_REASON = "사용자 요청 취소";
    public static final int DEFAULT_TAX_FREE_AMOUNT = 0;

    public static final int CONNECT_TIMEOUT_MS = 3000;
    public static final int READ_TIMEOUT_MS = 5000;
}
