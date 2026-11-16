package org.paybridge.controller;

import tools.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import java.security.MessageDigest;
import java.util.Base64;
import java.util.function.Consumer;

@Tag(name = "Webhook", description = "PG사 웹훅 수신 API — HMAC-SHA256 서명 검증 (secret-key 미설정 시 로컬 개발용으로 검증 생략)")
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

    @Operation(summary = "TOSS 웹훅 수신", description = "TossPayments-Signature 헤더의 HMAC 서명을 검증한 뒤 결제 상태를 반영합니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "처리 성공 (중복/무시된 이벤트 포함)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "서명 검증 실패")
    })
    @PostMapping("/toss")
    public ResponseEntity<Void> handleToss(
            @RequestHeader(value = "TossPayments-Signature", required = false) String signature,
            HttpServletRequest request) throws Exception {
        return handleWebhook("TOSS", webhookSecretKey, signature, request,
                TossWebhookPayload.class, tossWebhookService::handle);
    }

    @Operation(summary = "KakaoPay 웹훅 수신", description = "Kakao-Signature 헤더의 HMAC 서명을 검증한 뒤 결제 상태를 반영합니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "처리 성공 (중복/무시된 이벤트 포함)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "서명 검증 실패")
    })
    @PostMapping("/kakao")
    public ResponseEntity<Void> handleKakao(
            @RequestHeader(value = "Kakao-Signature", required = false) String signature,
            HttpServletRequest request) throws Exception {
        return handleWebhook("KAKAO", kakaoWebhookSecretKey, signature, request,
                KakaoPayWebhookPayload.class, kakaoPayWebhookService::handle);
    }

    @Operation(summary = "NicePay 웹훅 수신", description = "Nice-Signature 헤더의 HMAC 서명을 검증한 뒤 결제 상태를 반영합니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "처리 성공 (중복/무시된 이벤트 포함)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "서명 검증 실패")
    })
    @PostMapping("/nice")
    public ResponseEntity<Void> handleNice(
            @RequestHeader(value = "Nice-Signature", required = false) String signature,
            HttpServletRequest request) throws Exception {
        return handleWebhook("NICE", niceWebhookSecretKey, signature, request,
                NicePayWebhookPayload.class, nicePayWebhookService::handle);
    }

    @Operation(summary = "NaverPay 웹훅 수신", description = "Naver-Signature 헤더의 HMAC 서명을 검증한 뒤 결제 상태를 반영합니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "처리 성공 (중복/무시된 이벤트 포함)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "서명 검증 실패")
    })
    @PostMapping("/naver")
    public ResponseEntity<Void> handleNaver(
            @RequestHeader(value = "Naver-Signature", required = false) String signature,
            HttpServletRequest request) throws Exception {
        return handleWebhook("NAVER", naverWebhookSecretKey, signature, request,
                NaverPayWebhookPayload.class, naverPayWebhookService::handle);
    }

    @Operation(summary = "PAYCO 웹훅 수신", description = "Payco-Signature 헤더의 HMAC 서명을 검증한 뒤 결제 상태를 반영합니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "처리 성공 (중복/무시된 이벤트 포함)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "서명 검증 실패")
    })
    @PostMapping("/payco")
    public ResponseEntity<Void> handlePayco(
            @RequestHeader(value = "Payco-Signature", required = false) String signature,
            HttpServletRequest request) throws Exception {
        return handleWebhook("PAYCO", paycoWebhookSecretKey, signature, request,
                PaycoWebhookPayload.class, paycoWebhookService::handle);
    }

    private <T> ResponseEntity<Void> handleWebhook(
            String provider, String secretKey, String signature,
            HttpServletRequest request, Class<T> payloadType, Consumer<T> handler) throws Exception {
        byte[] rawBody = request.getInputStream().readAllBytes();
        if (!secretKey.isBlank() && !verifySignature(secretKey, signature, rawBody)) {
            log.warn("Webhook signature verification failed provider={}", provider);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        // 해석 불가한 payload는 재시도해도 결과가 달라지지 않으므로 200으로 응답해 PG 재시도를 막는다.
        // 5xx를 반환하면 절대 성공할 수 없는 요청에 대해 PG가 재시도를 반복한다.
        // docs/EXCEPTION_FINDINGS.md E-3 참고.
        T payload;
        try {
            payload = objectMapper.readValue(rawBody, payloadType);
        } catch (Exception e) {
            log.warn("Webhook payload unparseable provider={} — ignored", provider);
            return ResponseEntity.ok().build();
        }

        handler.accept(payload);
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
            return MessageDigest.isEqual(
                    computed.getBytes(StandardCharsets.UTF_8),
                    signature.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return false;
        }
    }
}
