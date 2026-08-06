package org.paybridge.gateway.kakao;

import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.gateway.GatewayHttpClientFactory;
import org.paybridge.gateway.kakao.dto.KakaoCancelRequest;
import org.paybridge.gateway.kakao.dto.KakaoCancelResponse;
import org.paybridge.gateway.kakao.dto.KakaoPayApproveRequest;
import org.paybridge.gateway.kakao.dto.KakaoPayApproveResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

@Component
public class KakaoPayClient {

    private final RestClient restClient;
    private final String cid;

    public KakaoPayClient(
            @Value("${kakao.api.admin-key}") String adminKey,
            @Value("${kakao.api.cid}") String cid,
            @Value("${kakao.api.base-url:https://kapi.kakao.com}") String baseUrl) {
        this.cid = cid;
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(GatewayHttpClientFactory.create())
                .defaultHeader("Authorization", "KakaoAK " + adminKey)
                .build();
    }

    public KakaoPayApproveResponse approve(KakaoPayApproveRequest request) {
        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        params.add("cid", cid);
        params.add("tid", request.getTid());
        params.add("partner_order_id", request.getPartnerOrderId());
        params.add("partner_user_id", request.getPartnerUserId());
        params.add("pg_token", request.getPgToken());

        return restClient.post()
                .uri("/v1/payment/approve")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(params)
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, res) -> {
                    throw new BusinessException(ErrorCode.PAYMENT_GATEWAY_ERROR);
                })
                .body(KakaoPayApproveResponse.class);
    }

    public KakaoCancelResponse cancel(KakaoCancelRequest request) {
        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        params.add("cid", cid);
        params.add("tid", request.getTid());
        params.add("cancel_amount", String.valueOf(request.getCancelAmount()));
        params.add("cancel_tax_free_amount", String.valueOf(request.getCancelTaxFreeAmount()));

        return restClient.post()
                .uri("/v1/payment/cancel")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(params)
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, res) -> {
                    throw new BusinessException(ErrorCode.PAYMENT_GATEWAY_ERROR);
                })
                .body(KakaoCancelResponse.class);
    }
}
