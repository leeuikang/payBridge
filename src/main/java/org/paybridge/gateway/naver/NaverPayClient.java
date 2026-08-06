package org.paybridge.gateway.naver;

import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.gateway.GatewayHttpClientFactory;
import org.paybridge.gateway.naver.dto.NaverPayApproveRequest;
import org.paybridge.gateway.naver.dto.NaverPayApproveResponse;
import org.paybridge.gateway.naver.dto.NaverPayCancelRequest;
import org.paybridge.gateway.naver.dto.NaverPayCancelResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class NaverPayClient {

    private final RestClient restClient;

    public NaverPayClient(
            @Value("${naver.api.client-id}") String clientId,
            @Value("${naver.api.client-secret}") String clientSecret,
            @Value("${naver.api.base-url:https://apis.naver.com}") String baseUrl) {
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(GatewayHttpClientFactory.create())
                .defaultHeader("X-Naver-Client-Id", clientId)
                .defaultHeader("X-Naver-Client-Secret", clientSecret)
                .build();
    }

    public NaverPayApproveResponse approve(NaverPayApproveRequest request) {
        return restClient.post()
                .uri("/naverpay/payments/v2.2/apply/payment")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, res) -> {
                    throw new BusinessException(ErrorCode.PAYMENT_GATEWAY_ERROR);
                })
                .body(NaverPayApproveResponse.class);
    }

    public NaverPayCancelResponse cancel(NaverPayCancelRequest request) {
        return restClient.post()
                .uri("/naverpay/payments/v1/cancel")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, res) -> {
                    throw new BusinessException(ErrorCode.PAYMENT_GATEWAY_ERROR);
                })
                .body(NaverPayCancelResponse.class);
    }
}
