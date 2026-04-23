package org.paybridge.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.paybridge.gateway.kakao.dto.KakaoPayWebhookPayload;
import org.paybridge.gateway.naver.dto.NaverPayWebhookPayload;
import org.paybridge.gateway.nice.dto.NicePayWebhookPayload;
import org.paybridge.gateway.payco.dto.PaycoWebhookPayload;
import org.paybridge.gateway.toss.dto.TossWebhookPayload;
import org.paybridge.service.KakaoPayWebhookService;
import org.paybridge.service.NaverPayWebhookService;
import org.paybridge.service.NicePayWebhookService;
import org.paybridge.service.PaycoWebhookService;
import org.paybridge.service.TossWebhookService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.willDoNothing;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@TestPropertySource(properties = {
        "toss.api.webhook-secret-key=test-webhook-secret",
        "kakao.api.webhook-secret-key=test-kakao-secret",
        "nice.api.webhook-secret-key=test-nice-secret",
        "nice.api.client-id=test-client-id",
        "nice.api.secret-key=test-secret-key",
        "naver.api.webhook-secret-key=test-naver-secret",
        "naver.api.client-id=test-naver-client-id",
        "naver.api.client-secret=test-naver-client-secret",
        "payco.api.webhook-secret-key=test-payco-secret",
        "payco.api.client-id=test-payco-client-id",
        "payco.api.client-secret=test-payco-client-secret"
})
class WebhookControllerTest {

    private static final String TOSS_WEBHOOK_SECRET = "test-webhook-secret";
    private static final String KAKAO_WEBHOOK_SECRET = "test-kakao-secret";
    private static final String NICE_WEBHOOK_SECRET = "test-nice-secret";
    private static final String NAVER_WEBHOOK_SECRET = "test-naver-secret";
    private static final String PAYCO_WEBHOOK_SECRET = "test-payco-secret";

    @Autowired
    private WebApplicationContext wac;

    @MockitoBean
    private TossWebhookService tossWebhookService;

    @MockitoBean
    private KakaoPayWebhookService kakaoPayWebhookService;

    @MockitoBean
    private NicePayWebhookService nicePayWebhookService;

    @MockitoBean
    private NaverPayWebhookService naverPayWebhookService;

    @MockitoBean
    private PaycoWebhookService paycoWebhookService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
    }

    private String computeSignature(String secret, byte[] body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return Base64.getEncoder().encodeToString(mac.doFinal(body));
    }

    private String buildTossPayload() {
        return """
                {
                  "eventType": "PAYMENT_STATUS_CHANGED",
                  "createdAt": "2026-04-22T10:00:00+09:00",
                  "data": {
                    "paymentKey": "toss_key_123",
                    "orderId": "1",
                    "status": "DONE"
                  }
                }
                """;
    }

    private String buildKakaoPayload() {
        return """
                {
                  "cid": "TC0ONETIME",
                  "tid": "T1234567890",
                  "status": "SUCCESS_PAYMENT",
                  "partner_order_id": "1",
                  "partner_user_id": "1"
                }
                """;
    }

    private String buildNicePayload() {
        return """
                {
                  "resultCode": "0000",
                  "resultMsg": "정상 처리되었습니다.",
                  "tid": "nicepay_tid_123",
                  "orderId": "1",
                  "amount": 10000,
                  "status": "paid"
                }
                """;
    }

    private String buildNaverPayload() {
        return """
                {
                  "paymentId": "naver_payment_id_123",
                  "merchantPayKey": "1",
                  "merchantUserKey": "1",
                  "status": "PAYMENT_COMPLETED"
                }
                """;
    }

    private String buildPaycoPayload() {
        return """
                {
                  "status": "PAYMENT_COMPLETE",
                  "orderNo": "1",
                  "paySeqNo": "pay_seq_no_abc",
                  "totalAmt": 10000
                }
                """;
    }

    @Test
    void handleToss_유효한_서명이면_200을_반환한다() throws Exception {
        // Arrange
        String body = buildTossPayload();
        String signature = computeSignature(TOSS_WEBHOOK_SECRET, body.getBytes(StandardCharsets.UTF_8));
        willDoNothing().given(tossWebhookService).handle(any(TossWebhookPayload.class));

        // Act & Assert
        mockMvc.perform(post("/api/v1/webhooks/toss")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("TossPayments-Signature", signature)
                        .content(body))
                .andExpect(status().isOk());
    }

    @Test
    void handleToss_유효하지_않은_서명이면_401을_반환한다() throws Exception {
        // Arrange
        String body = buildTossPayload();

        // Act & Assert
        mockMvc.perform(post("/api/v1/webhooks/toss")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("TossPayments-Signature", "invalid-signature")
                        .content(body))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void handleKakao_유효한_서명이면_200을_반환한다() throws Exception {
        // Arrange
        String body = buildKakaoPayload();
        String signature = computeSignature(KAKAO_WEBHOOK_SECRET, body.getBytes(StandardCharsets.UTF_8));
        willDoNothing().given(kakaoPayWebhookService).handle(any(KakaoPayWebhookPayload.class));

        // Act & Assert
        mockMvc.perform(post("/api/v1/webhooks/kakao")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Kakao-Signature", signature)
                        .content(body))
                .andExpect(status().isOk());
    }

    @Test
    void handleKakao_유효하지_않은_서명이면_401을_반환한다() throws Exception {
        // Arrange
        String body = buildKakaoPayload();

        // Act & Assert
        mockMvc.perform(post("/api/v1/webhooks/kakao")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Kakao-Signature", "invalid-signature")
                        .content(body))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void handleNice_유효한_서명이면_200을_반환한다() throws Exception {
        // Arrange
        String body = buildNicePayload();
        String signature = computeSignature(NICE_WEBHOOK_SECRET, body.getBytes(StandardCharsets.UTF_8));
        willDoNothing().given(nicePayWebhookService).handle(any(NicePayWebhookPayload.class));

        // Act & Assert
        mockMvc.perform(post("/api/v1/webhooks/nice")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Nice-Signature", signature)
                        .content(body))
                .andExpect(status().isOk());
    }

    @Test
    void handleNice_유효하지_않은_서명이면_401을_반환한다() throws Exception {
        // Arrange
        String body = buildNicePayload();

        // Act & Assert
        mockMvc.perform(post("/api/v1/webhooks/nice")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Nice-Signature", "invalid-signature")
                        .content(body))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void handleNaver_유효한_서명이면_200을_반환한다() throws Exception {
        // Arrange
        String body = buildNaverPayload();
        String signature = computeSignature(NAVER_WEBHOOK_SECRET, body.getBytes(StandardCharsets.UTF_8));
        willDoNothing().given(naverPayWebhookService).handle(any(NaverPayWebhookPayload.class));

        // Act & Assert
        mockMvc.perform(post("/api/v1/webhooks/naver")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Naver-Signature", signature)
                        .content(body))
                .andExpect(status().isOk());
    }

    @Test
    void handleNaver_유효하지_않은_서명이면_401을_반환한다() throws Exception {
        // Arrange
        String body = buildNaverPayload();

        // Act & Assert
        mockMvc.perform(post("/api/v1/webhooks/naver")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Naver-Signature", "invalid-signature")
                        .content(body))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void handlePayco_유효한_서명이면_200을_반환한다() throws Exception {
        // Arrange
        String body = buildPaycoPayload();
        String signature = computeSignature(PAYCO_WEBHOOK_SECRET, body.getBytes(StandardCharsets.UTF_8));
        willDoNothing().given(paycoWebhookService).handle(any(PaycoWebhookPayload.class));

        // Act & Assert
        mockMvc.perform(post("/api/v1/webhooks/payco")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Payco-Signature", signature)
                        .content(body))
                .andExpect(status().isOk());
    }

    @Test
    void handlePayco_유효하지_않은_서명이면_401을_반환한다() throws Exception {
        // Arrange
        String body = buildPaycoPayload();

        // Act & Assert
        mockMvc.perform(post("/api/v1/webhooks/payco")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Payco-Signature", "invalid-signature")
                        .content(body))
                .andExpect(status().isUnauthorized());
    }
}
