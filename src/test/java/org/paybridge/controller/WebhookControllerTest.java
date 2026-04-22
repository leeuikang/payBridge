package org.paybridge.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.paybridge.gateway.toss.dto.TossWebhookPayload;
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
@TestPropertySource(properties = "toss.api.webhook-secret-key=test-webhook-secret")
class WebhookControllerTest {

    private static final String WEBHOOK_SECRET = "test-webhook-secret";

    @Autowired
    private WebApplicationContext wac;

    @MockitoBean
    private TossWebhookService tossWebhookService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(wac).build();
    }

    private String computeSignature(byte[] body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(WEBHOOK_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return Base64.getEncoder().encodeToString(mac.doFinal(body));
    }

    private String buildPayload() {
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

    @Test
    void handleToss_유효한_서명이면_200을_반환한다() throws Exception {
        // Arrange
        String body = buildPayload();
        String signature = computeSignature(body.getBytes(StandardCharsets.UTF_8));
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
        String body = buildPayload();

        // Act & Assert
        mockMvc.perform(post("/api/v1/webhooks/toss")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("TossPayments-Signature", "invalid-signature")
                        .content(body))
                .andExpect(status().isUnauthorized());
    }
}
