package org.paybridge.gateway.nice;

import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.gateway.GatewayHttpClientFactory;
import org.paybridge.gateway.nice.dto.NicePayApproveRequest;
import org.paybridge.gateway.nice.dto.NicePayApproveResponse;
import org.paybridge.gateway.nice.dto.NicePayCancelRequest;
import org.paybridge.gateway.nice.dto.NicePayCancelResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Component
public class NicePayClient {

    private final RestClient restClient;

    public NicePayClient(
            @Value("${nice.api.client-id}") String clientId,
            @Value("${nice.api.secret-key}") String secretKey,
            @Value("${nice.api.base-url:https://api.nicepay.co.kr}") String baseUrl) {
        String credentials = Base64.getEncoder()
                .encodeToString((clientId + ":" + secretKey).getBytes(StandardCharsets.UTF_8));
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(GatewayHttpClientFactory.create())
                .defaultHeader("Authorization", "Basic " + credentials)
                .build();
    }

    public NicePayApproveResponse approve(String tid, NicePayApproveRequest request) {
        return restClient.post()
                .uri("/v1/payments/{tid}", tid)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, res) -> {
                    throw new BusinessException(ErrorCode.PAYMENT_GATEWAY_ERROR);
                })
                .body(NicePayApproveResponse.class);
    }

    public NicePayCancelResponse cancel(String tid, NicePayCancelRequest request) {
        return restClient.post()
                .uri("/v1/payments/{tid}/cancel", tid)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, res) -> {
                    throw new BusinessException(ErrorCode.PAYMENT_GATEWAY_ERROR);
                })
                .body(NicePayCancelResponse.class);
    }
}
