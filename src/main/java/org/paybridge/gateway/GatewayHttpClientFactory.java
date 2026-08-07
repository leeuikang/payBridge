package org.paybridge.gateway;

import org.springframework.http.client.JdkClientHttpRequestFactory;

import java.net.http.HttpClient;
import java.time.Duration;

public final class GatewayHttpClientFactory {

    private GatewayHttpClientFactory() {
    }

    public static JdkClientHttpRequestFactory create() {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(GatewayConstants.CONNECT_TIMEOUT_MS))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(GatewayConstants.READ_TIMEOUT_MS));
        return requestFactory;
    }
}
