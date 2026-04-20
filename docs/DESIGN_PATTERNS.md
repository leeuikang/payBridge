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
public class Payment {
    private Long id;
    private int amount;
    private String currency;
    private PaymentStatus status;
}

// 사용
Payment payment = Payment.builder()
    .amount(10000)
    .currency("KRW")
    .status(PaymentStatus.PENDING)
    .build();
```

**언제 사용**: 생성자 파라미터가 3개 이상이거나, 선택적 필드가 많을 때

---

### 정적 팩토리 메서드 (Static Factory Method)
생성자 대신 의미 있는 이름의 정적 메서드로 객체 생성.

```java
public class Money {
    private final int amount;
    private final String currency;

    private Money(int amount, String currency) {
        this.amount = amount;
        this.currency = currency;
    }

    public static Money of(int amount, String currency) {
        if (amount <= 0) throw new IllegalArgumentException("금액은 0보다 커야 합니다.");
        return new Money(amount, currency);
    }

    public static Money won(int amount) {
        return of(amount, "KRW");
    }
}
```

**언제 사용**: 생성 시 유효성 검증이 필요하거나, 명확한 이름으로 의도를 표현하고 싶을 때

---

## 구조 패턴 (Structural Patterns)

### 어댑터 패턴 (Adapter)
외부 결제 게이트웨이 등 서드파티 API를 내부 인터페이스로 변환.

```java
// 내부 인터페이스
public interface PaymentGateway {
    PaymentResult charge(int amount, String currency);
}

// 외부 라이브러리 어댑터
public class TossPaymentsAdapter implements PaymentGateway {
    private final TossPaymentsClient client;

    @Override
    public PaymentResult charge(int amount, String currency) {
        TossResponse response = client.requestPayment(amount, currency);
        return PaymentResult.from(response);
    }
}
```

**언제 사용**: 외부 라이브러리/API를 내부 도메인 인터페이스에 맞게 감쌀 때

---

### 파사드 패턴 (Facade)
복잡한 서브시스템을 단순한 인터페이스로 제공.

```java
// 여러 서비스를 조합하는 파사드
@Service
@RequiredArgsConstructor
public class PaymentFacade {
    private final PaymentService paymentService;
    private final NotificationService notificationService;
    private final AuditService auditService;

    public PaymentResult processAndNotify(PaymentRequest request) {
        PaymentResult result = paymentService.process(request);
        notificationService.sendReceipt(result);
        auditService.record(result);
        return result;
    }
}
```

**언제 사용**: 여러 서비스를 조합하는 복잡한 유스케이스를 단순화할 때

---

## 행동 패턴 (Behavioral Patterns)

### 전략 패턴 (Strategy)
결제 수단별 처리 로직을 교체 가능하게 구성.

```java
// 전략 인터페이스
public interface PaymentStrategy {
    PaymentResult execute(PaymentRequest request);
    PaymentMethod supportedMethod();
}

// 구현체
@Component
public class CardPaymentStrategy implements PaymentStrategy {
    @Override
    public PaymentResult execute(PaymentRequest request) { ... }

    @Override
    public PaymentMethod supportedMethod() { return PaymentMethod.CARD; }
}

@Component
public class TransferPaymentStrategy implements PaymentStrategy {
    @Override
    public PaymentResult execute(PaymentRequest request) { ... }

    @Override
    public PaymentMethod supportedMethod() { return PaymentMethod.TRANSFER; }
}

// 컨텍스트
@Service
@RequiredArgsConstructor
public class PaymentProcessor {
    private final List<PaymentStrategy> strategies;

    public PaymentResult process(PaymentRequest request) {
        return strategies.stream()
            .filter(s -> s.supportedMethod() == request.getMethod())
            .findFirst()
            .orElseThrow(() -> new UnsupportedPaymentMethodException(request.getMethod()))
            .execute(request);
    }
}
```

**언제 사용**: 동일한 행동을 다양한 방식으로 처리해야 할 때 (결제 수단, 알림 채널 등)

---

### 템플릿 메서드 패턴 (Template Method)
공통 흐름을 정의하고 세부 구현은 하위 클래스에 위임.

```java
public abstract class AbstractPaymentProcessor {

    // 템플릿 메서드
    public final PaymentResult process(PaymentRequest request) {
        validate(request);
        PaymentResult result = executePayment(request);
        postProcess(result);
        return result;
    }

    protected abstract void validate(PaymentRequest request);
    protected abstract PaymentResult executePayment(PaymentRequest request);

    // 선택적 훅 메서드
    protected void postProcess(PaymentResult result) {
        // 기본 구현 (비어있음)
    }
}
```

**언제 사용**: 알고리즘의 뼈대는 같지만 일부 단계만 다를 때

---

### 옵저버 패턴 (Observer) — Spring 이벤트 활용
결제 완료 후 알림, 포인트 적립 등 부가 처리를 이벤트로 분리.

```java
// 이벤트 정의
public record PaymentCompletedEvent(Payment payment) {}

// 이벤트 발행
@Service
@RequiredArgsConstructor
public class PaymentService {
    private final ApplicationEventPublisher eventPublisher;

    public void complete(Payment payment) {
        // 결제 처리 로직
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

## 안티패턴 (피해야 할 패턴)

| 안티패턴 | 문제점 | 대안 |
|----------|--------|------|
| God Class | 하나의 클래스가 너무 많은 책임 | SRP 적용, 클래스 분리 |
| 서비스에서 직접 외부 API 호출 | 테스트 어려움, 높은 결합도 | 어댑터 패턴으로 추상화 |
| 엔티티에 비즈니스 로직 없음 (Anemic Domain) | 도메인 로직이 Service에 산재 | 도메인 객체에 로직 이동 |
| 매직 넘버/문자열 | 의미 불명확, 변경 어려움 | 상수 또는 Enum 사용 |
| Null 반환 | NullPointerException 위험 | `Optional<T>` 사용 |

---

## 패턴 선택 가이드

```
새로운 기능을 추가할 때:
  ├── 객체 생성이 복잡한가?         → Builder / Static Factory
  ├── 외부 라이브러리를 사용하는가?  → Adapter
  ├── 처리 방식이 여러 가지인가?    → Strategy
  ├── 공통 흐름이 있고 일부만 다른가? → Template Method
  └── 핵심 로직에 부가 기능이 붙는가? → Observer (Spring Event)
```
