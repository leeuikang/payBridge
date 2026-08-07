# 디자인 패턴 가이드

## 개요

이 문서는 payBridge 프로젝트에서 권장하는 디자인 패턴과 그 적용 방법을 설명합니다.
패턴은 목적에 맞게 선택하며, 불필요한 복잡성 추가는 지양합니다.

---

## 생성 패턴 (Creational Patterns)

### 빌더 패턴 (Builder)
복잡한 객체 생성 시 사용. Lombok의 `@Builder` 활용 권장.

```java
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Order {
    private Long id;
    private int totalAmount;
    private String shippingAddress;
    private OrderStatus status;
}

// 사용
Order order = Order.builder()
    .status(OrderStatus.PENDING)
    .totalAmount(10000)
    .shippingAddress("서울시 강남구")
    .build();
```

**언제 사용**: 생성자 파라미터가 3개 이상이거나, 선택적 필드가 많을 때

---

### 정적 팩토리 메서드 (Static Factory Method)
생성자 대신 의미 있는 이름의 정적 메서드로 객체 생성.

```java
// PaymentGatewayResult — 성공/실패 명확히 구분
public class PaymentGatewayResult {
    public static PaymentGatewayResult success(String transactionId) {
        return new PaymentGatewayResult(true, transactionId, null, null);
    }

    public static PaymentGatewayResult failure(String errorCode, String errorMessage) {
        return new PaymentGatewayResult(false, null, errorCode, errorMessage);
    }
}

// ApiResponse — 성공 응답 생성
public static <T> ApiResponse<T> ok(T data) {
    return new ApiResponse<>(true, data, null, LocalDateTime.now());
}
```

**언제 사용**: 생성 시 유효성 검증이 필요하거나, 의미 있는 이름으로 생성 의도를 표현할 때

---

## 구조 패턴 (Structural Patterns)

### 어댑터 패턴 (Adapter)
각 PG사의 서로 다른 API를 공통 인터페이스(`PaymentGateway`)로 추상화.

```java
// 공통 인터페이스
public interface PaymentGateway {
    PaymentGatewayResult charge(Payment payment);
    PaymentGatewayResult cancel(Payment payment);
    boolean supports(PaymentGatewayProvider provider);
}

// 토스페이먼츠 Adapter — 구체 구현
@Slf4j
@Component
@RequiredArgsConstructor
public class TossPaymentsAdapter implements PaymentGateway {

    private final TossPaymentsClient tossPaymentsClient;

    @Override
    public PaymentGatewayResult charge(Payment payment) {
        log.debug("Charging via TOSS paymentKey={} amount={}",
                payment.getGatewayPaymentKey(), payment.getAmount());
        try {
            TossConfirmRequest request = TossConfirmRequest.builder()
                    .paymentKey(payment.getGatewayPaymentKey())
                    .orderId(String.valueOf(payment.getOrder().getId()))
                    .amount(payment.getAmount())
                    .build();
            TossConfirmResponse response = tossPaymentsClient.confirm(request);
            log.info("Charge successful via TOSS transactionId={}", response.getPaymentKey());
            return PaymentGatewayResult.success(response.getPaymentKey());
        } catch (BusinessException e) {
            log.warn("Charge failed via TOSS errorCode={}", e.getErrorCode().name());
            return PaymentGatewayResult.failure(e.getErrorCode().name(), e.getErrorCode().getMessage());
        } catch (Exception e) {
            log.warn("Charge unavailable via TOSS", e);
            return PaymentGatewayResult.failure(GatewayConstants.GATEWAY_UNAVAILABLE, "결제 게이트웨이에 연결할 수 없습니다.");
        }
    }

    @Override
    public boolean supports(PaymentGatewayProvider provider) {
        return provider == PaymentGatewayProvider.TOSS;
    }
}
```

5개 PG사(TOSS, KAKAO, NICE, NAVER, PAYCO) 모두 동일한 구조로 구현됩니다.

**언제 사용**: 외부 API를 내부 도메인 인터페이스에 맞게 감쌀 때

---

## 행동 패턴 (Behavioral Patterns)

### 전략 패턴 (Strategy)
`PaymentGatewayFactory`가 `supports()` 메서드를 통해 PG사에 맞는 Adapter를 선택합니다.

```java
// Factory — Spring이 주입한 모든 PaymentGateway 구현체 중 적합한 것 선택
@Component
@RequiredArgsConstructor
public class PaymentGatewayFactory {

    private final List<PaymentGateway> gateways;

    public PaymentGateway getGateway(PaymentGatewayProvider provider) {
        return gateways.stream()
                .filter(g -> g.supports(provider))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.UNSUPPORTED_PAYMENT_GATEWAY));
    }
}

// 사용 (PaymentService)
PaymentGateway gateway = gatewayFactory.getGateway(payment.getPaymentMethod().getGatewayProvider());
PaymentGatewayResult result = gateway.charge(payment);
```

**언제 사용**: 동일한 인터페이스를 다양한 방식으로 처리해야 할 때 (PG사별 결제 처리)

---

### 옵저버 패턴 (Observer) — Spring 이벤트 활용
결제 완료 후 알림, 포인트 적립 등 부가 처리를 이벤트로 분리 (현재 미적용, 확장 시 참고).

```java
// 이벤트 정의
public record PaymentCompletedEvent(Payment payment) {}

// 이벤트 발행
@Service
@RequiredArgsConstructor
public class PaymentService {
    private final ApplicationEventPublisher eventPublisher;

    public void complete(Payment payment) {
        payment.complete(transactionId);
        eventPublisher.publishEvent(new PaymentCompletedEvent(payment));
    }
}

// 이벤트 구독
@Component
public class NotificationHandler {
    @EventListener
    public void onPaymentCompleted(PaymentCompletedEvent event) {
        // 알림 발송 로직
    }
}
```

**언제 사용**: 핵심 로직과 부가 로직을 결합도 없이 분리하고 싶을 때

---

### 웹훅 처리 패턴

각 PG사의 웹훅은 `WebhookController` → `{PG사}WebhookService` 구조로 처리합니다.

```java
// WebhookController — 5개 PG사 엔드포인트가 공통 handleWebhook()으로 위임 (서명 검증 로직 중복 제거)
@PostMapping("/toss")
public ResponseEntity<Void> handleToss(
        @RequestHeader(value = "TossPayments-Signature", required = false) String signature,
        HttpServletRequest request) throws Exception {
    return handleWebhook("TOSS", webhookSecretKey, signature, request,
            TossWebhookPayload.class, tossWebhookService::handle);
}

private <T> ResponseEntity<Void> handleWebhook(
        String provider, String secretKey, String signature,
        HttpServletRequest request, Class<T> payloadType, Consumer<T> handler) throws Exception {
    byte[] rawBody = request.getInputStream().readAllBytes();
    if (!secretKey.isBlank() && !verifySignature(secretKey, signature, rawBody)) {
        log.warn("Webhook signature verification failed provider={}", provider);
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    handler.accept(objectMapper.readValue(rawBody, payloadType));
    return ResponseEntity.ok().build();
}

// TossWebhookService — 멱등성 보장 + 로깅
@Service
public class TossWebhookService {
    public void handle(TossWebhookPayload payload) {
        // 1. orderId 파싱 (NumberFormatException 방어)
        // 2. 중복 이벤트 확인 (이미 COMPLETED면 무시)
        // 3. 상태에 따른 도메인 처리 (complete / fail)
        // 4. INFO/WARN 로깅
    }
}
```

서명 검증은 HMAC-SHA256을 사용하며, `webhook-secret-key`가 비어 있으면 검증을 생략합니다(로컬 개발용).

---

## 안티패턴 (피해야 할 패턴)

| 안티패턴 | 문제점 | 대안 |
|----------|--------|------|
| God Class | 하나의 클래스가 너무 많은 책임 | SRP 적용, 클래스 분리 |
| 서비스에서 직접 외부 API 호출 | 테스트 어려움, 높은 결합도 | Adapter 패턴으로 추상화 |
| 엔티티에 비즈니스 로직 없음 (Anemic Domain) | 도메인 로직이 Service에 산재 | 도메인 객체에 로직 이동 |
| 소유권 검증 누락 | 타인 리소스 무단 접근 | Service 레이어에서 userId 비교 후 ACCESS_DENIED |
| N+1 쿼리 | 루프 안에서 연관 엔티티 lazy load | JOIN FETCH 쿼리 (`findByIdWithDetails`, `findByIdInWithItems`) |
| 매직 넘버/문자열 | 의미 불명확, 변경 어려움 | `GatewayConstants` 등 상수 클래스 사용 |
| Controller에서 userId 직접 수신 | 위조 가능, 보안 취약 | `@AuthenticationPrincipal`로 인증된 userId 사용 |

---

## 패턴 선택 가이드

```
새로운 기능을 추가할 때:
  ├── 객체 생성이 복잡한가?              → Builder / Static Factory
  ├── 새 PG사를 추가하는가?             → Adapter (PaymentGateway 구현)
  ├── PG사 웹훅을 처리하는가?           → WebhookController + WebhookService
  ├── 처리 방식이 여러 가지인가?         → Strategy (PaymentGatewayFactory)
  ├── 공통 흐름이 있고 일부만 다른가?   → Template Method
  └── 핵심 로직에 부가 기능이 붙는가?   → Observer (Spring Event)
```
