package org.paybridge.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.paybridge.dto.request.PaymentMethodRequest;
import org.paybridge.dto.response.ApiResponse;
import org.paybridge.dto.response.PaymentMethodResponse;
import org.paybridge.security.UserPrincipal;
import org.paybridge.service.PaymentMethodService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "PaymentMethod", description = "결제수단 관리 API")
@RestController
@RequestMapping("/api/v1/payment-methods")
@RequiredArgsConstructor
public class PaymentMethodController {

    private final PaymentMethodService paymentMethodService;

    @Operation(summary = "결제수단 등록", description = "사용자의 결제수단을 등록합니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "등록 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "유효하지 않은 입력값"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "사용자를 찾을 수 없음")
    })
    @PostMapping
    public ResponseEntity<ApiResponse<PaymentMethodResponse>> register(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody PaymentMethodRequest request) {
        PaymentMethodResponse response = PaymentMethodResponse.from(paymentMethodService.register(principal.getId(), request));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @Operation(summary = "결제수단 목록 조회", description = "사용자의 전체 결제수단 목록을 조회합니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "사용자를 찾을 수 없음")
    })
    @GetMapping
    public ResponseEntity<ApiResponse<List<PaymentMethodResponse>>> findAllByUserId(
            @AuthenticationPrincipal UserPrincipal principal) {
        List<PaymentMethodResponse> response = paymentMethodService.findAllByUserId(principal.getId()).stream()
                .map(PaymentMethodResponse::from)
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    @Operation(summary = "기본 결제수단 설정", description = "특정 결제수단을 기본 결제수단으로 설정합니다. 기존 기본 결제수단은 자동 해제됩니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "설정 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "다른 사용자의 결제수단"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "결제수단을 찾을 수 없음")
    })
    @PatchMapping("/{id}/default")
    public ResponseEntity<ApiResponse<Void>> setDefault(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {
        paymentMethodService.setDefault(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    @Operation(summary = "결제수단 삭제", description = "등록된 결제수단을 삭제합니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "삭제 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "다른 사용자의 결제수단"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "결제수단을 찾을 수 없음")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {
        paymentMethodService.delete(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.ok(null));
    }
}
