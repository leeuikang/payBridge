package org.paybridge.controller;

import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.HttpServletRequest;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Slf4j
@RestController
@RequestMapping("/api/v1/webhooks")
@RequiredArgsConstructor
public class WebhookController {

    private final ObjectMapper objectMapper;
    private final TossWebhookService tossWebhookService;
    private final KakaoPayWebhookService kakaoPayWebhookService;
    private final NicePayWebhookService nicePayWebhookService;
    private final NaverPayWebhookService naverPayWebhookService;
    private final PaycoWebhookService paycoWebhookService;

    @Value("${toss.api.webhook-secret-key:}")
    private String webhookSecretKey;

    @Value("${kakao.api.webhook-secret-key:}")
    private String kakaoWebhookSecretKey;

    @Value("${nice.api.webhook-secret-key:}")
    private String niceWebhookSecretKey;

    @Value("${naver.api.webhook-secret-key:}")
    private String naverWebhookSecretKey;

    @Value("${payco.api.webhook-secret-key:}")
    private String paycoWebhookSecretKey;

    @PostConstruct
    private void warnIfSecretKeysNotConfigured() {
        warnIfBlank("TOSS", webhookSecretKey);
        warnIfBlank("KAKAO", kakaoWebhookSecretKey);
        warnIfBlank("NICE", niceWebhookSecretKey);
        warnIfBlank("NAVER", naverWebhookSecretKey);
        warnIfBlank("PAYCO", paycoWebhookSecretKey);
    }

    private void warnIfBlank(String provider, String key) {
        if (key.isBlank()) {
            log.warn("Webhook secret key not configured provider={} — signature verification skipped", provider);
        }
    }

    @PostMapping("/toss")
    public ResponseEntity<Void> handleToss(
            @RequestHeader(value = "TossPayments-Signature", required = false) String signature,
            HttpServletRequest request) throws Exception {

        byte[] rawBody = request.getInputStream().readAllBytes();

        if (!webhookSecretKey.isBlank() && !verifySignature(webhookSecretKey, signature, rawBody)) {
            log.warn("Webhook signature verification failed provider=TOSS");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        TossWebhookPayload payload = objectMapper.readValue(rawBody, TossWebhookPayload.class);
        tossWebhookService.handle(payload);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/kakao")
    public ResponseEntity<Void> handleKakao(
            @RequestHeader(value = "Kakao-Signature", required = false) String signature,
            HttpServletRequest request) throws Exception {

        byte[] rawBody = request.getInputStream().readAllBytes();

        if (!kakaoWebhookSecretKey.isBlank() && !verifySignature(kakaoWebhookSecretKey, signature, rawBody)) {
            log.warn("Webhook signature verification failed provider=KAKAO");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        KakaoPayWebhookPayload payload = objectMapper.readValue(rawBody, KakaoPayWebhookPayload.class);
        kakaoPayWebhookService.handle(payload);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/nice")
    public ResponseEntity<Void> handleNice(
            @RequestHeader(value = "Nice-Signature", required = false) String signature,
            HttpServletRequest request) throws Exception {

        byte[] rawBody = request.getInputStream().readAllBytes();

        if (!niceWebhookSecretKey.isBlank() && !verifySignature(niceWebhookSecretKey, signature, rawBody)) {
            log.warn("Webhook signature verification failed provider=NICE");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        NicePayWebhookPayload payload = objectMapper.readValue(rawBody, NicePayWebhookPayload.class);
        nicePayWebhookService.handle(payload);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/naver")
    public ResponseEntity<Void> handleNaver(
            @RequestHeader(value = "Naver-Signature", required = false) String signature,
            HttpServletRequest request) throws Exception {

        byte[] rawBody = request.getInputStream().readAllBytes();

        if (!naverWebhookSecretKey.isBlank() && !verifySignature(naverWebhookSecretKey, signature, rawBody)) {
            log.warn("Webhook signature verification failed provider=NAVER");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        NaverPayWebhookPayload payload = objectMapper.readValue(rawBody, NaverPayWebhookPayload.class);
        naverPayWebhookService.handle(payload);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/payco")
    public ResponseEntity<Void> handlePayco(
            @RequestHeader(value = "Payco-Signature", required = false) String signature,
            HttpServletRequest request) throws Exception {

        byte[] rawBody = request.getInputStream().readAllBytes();

        if (!paycoWebhookSecretKey.isBlank() && !verifySignature(paycoWebhookSecretKey, signature, rawBody)) {
            log.warn("Webhook signature verification failed provider=PAYCO");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        PaycoWebhookPayload payload = objectMapper.readValue(rawBody, PaycoWebhookPayload.class);
        paycoWebhookService.handle(payload);
        return ResponseEntity.ok().build();
    }

    private boolean verifySignature(String secretKey, String signature, byte[] rawBody) {
        if (signature == null) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secretKey.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String computed = Base64.getEncoder().encodeToString(mac.doFinal(rawBody));
            return computed.equals(signature);
        } catch (Exception e) {
            return false;
        }
    }
}
