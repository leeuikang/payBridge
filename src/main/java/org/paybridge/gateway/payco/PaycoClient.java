package org.paybridge.gateway.payco;

import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.gateway.GatewayHttpClientFactory;
import org.paybridge.gateway.payco.dto.PaycoApproveRequest;
import org.paybridge.gateway.payco.dto.PaycoApproveResponse;
import org.paybridge.gateway.payco.dto.PaycoCancelRequest;
import org.paybridge.gateway.payco.dto.PaycoCancelResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class PaycoClient {

    private final RestClient restClient;

    public PaycoClient(
            @Value("${payco.api.client-id}") String clientId,
            @Value("${payco.api.client-secret}") String clientSecret,
            @Value("${payco.api.base-url:https://api.payco.com}") String baseUrl) {
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(GatewayHttpClientFactory.create())
                .defaultHeader("X-Payco-Client-Id", clientId)
                .defaultHeader("X-Payco-Client-Secret", clientSecret)
                .build();
    }

    public PaycoApproveResponse approve(PaycoApproveRequest request) {
        return restClient.post()
                .uri("/v1/payment/completeApprove")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, res) -> {
                    throw new BusinessException(ErrorCode.PAYMENT_GATEWAY_ERROR);
                })
                .body(PaycoApproveResponse.class);
    }

    public PaycoCancelResponse cancel(PaycoCancelRequest request) {
        return restClient.post()
                .uri("/v1/payment/cancel")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, res) -> {
                    throw new BusinessException(ErrorCode.PAYMENT_GATEWAY_ERROR);
                })
                .body(PaycoCancelResponse.class);
    }
}
