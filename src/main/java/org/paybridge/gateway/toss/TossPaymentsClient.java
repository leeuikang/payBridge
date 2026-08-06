package org.paybridge.gateway.toss;

import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.gateway.GatewayHttpClientFactory;
import org.paybridge.gateway.toss.dto.TossCancelRequest;
import org.paybridge.gateway.toss.dto.TossCancelResponse;
import org.paybridge.gateway.toss.dto.TossPaymentConfirmRequest;
import org.paybridge.gateway.toss.dto.TossPaymentConfirmResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Component
public class TossPaymentsClient {

    private final RestClient restClient;

    public TossPaymentsClient(
            @Value("${toss.api.secret-key}") String secretKey,
            @Value("${toss.api.base-url:https://api.tosspayments.com}") String baseUrl) {
        String credentials = Base64.getEncoder()
                .encodeToString((secretKey + ":").getBytes(StandardCharsets.UTF_8));
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(GatewayHttpClientFactory.create())
                .defaultHeader("Authorization", "Basic " + credentials)
                .build();
    }

    public TossPaymentConfirmResponse confirm(TossPaymentConfirmRequest request) {
        return restClient.post()
                .uri("/v1/payments/confirm")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, res) -> {
                    throw new BusinessException(ErrorCode.PAYMENT_GATEWAY_ERROR);
                })
                .body(TossPaymentConfirmResponse.class);
    }

    public TossCancelResponse cancel(String paymentKey, TossCancelRequest request) {
        return restClient.post()
                .uri("/v1/payments/{paymentKey}/cancel", paymentKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, res) -> {
                    throw new BusinessException(ErrorCode.PAYMENT_GATEWAY_ERROR);
                })
                .body(TossCancelResponse.class);
    }
}
