package org.paybridge.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.paybridge.gateway.toss.dto.TossWebhookPayload;
import org.paybridge.service.TossWebhookService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

@RestController
@RequestMapping("/api/v1/webhooks")
@RequiredArgsConstructor
public class WebhookController {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final TossWebhookService tossWebhookService;

    @Value("${toss.api.webhook-secret-key:}")
    private String webhookSecretKey;

    @PostMapping("/toss")
    public ResponseEntity<Void> handleToss(
            @RequestHeader(value = "TossPayments-Signature", required = false) String signature,
            HttpServletRequest request) throws Exception {

        byte[] rawBody = request.getInputStream().readAllBytes();

        if (!webhookSecretKey.isBlank() && !verifySignature(signature, rawBody)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        TossWebhookPayload payload = OBJECT_MAPPER.readValue(rawBody, TossWebhookPayload.class);
        tossWebhookService.handle(payload);
        return ResponseEntity.ok().build();
    }

    private boolean verifySignature(String signature, byte[] rawBody) {
        if (signature == null) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(
                    webhookSecretKey.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String computed = Base64.getEncoder().encodeToString(mac.doFinal(rawBody));
            return computed.equals(signature);
        } catch (Exception e) {
            return false;
        }
    }
}
