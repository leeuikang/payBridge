# 예외 상황 검토 결과 (Exception Handling Findings)

전체 소스 코드(`src/main/java/org/paybridge/`)의 예외 발생 경로 검토 결과입니다.
수정 완료 시 체크박스를 체크해 주세요.

- 검토일: 2026-11-16
- 검토 범위: 프레임워크 예외 매핑, 결제 보상 트랜잭션, 웹훅 수신, 인증 필터, 동시성
- 실측 근거: `@SpringBootTest(MOCK)` + MockMvc 프로브 테스트로 7개 케이스의 실제 응답 코드 확인 (E-1 참고)

---

## [Critical] 예외 매핑 (Exception Mapping)

### E-1 프레임워크 예외가 전부 500으로 응답됨

- [x] **수정 완료** — `GlobalExceptionHandler`에 구체 핸들러 4종 추가, `ErrorCode` 3종 추가.
  회귀 테스트는 `ExceptionMappingTest`로 승격.

**현상:**

`GlobalExceptionHandler`의 catch-all 핸들러가 Spring 프레임워크 예외를 먼저 가로챈다.
`ExceptionHandlerExceptionResolver`가 `DefaultHandlerExceptionResolver`보다 먼저 실행되고,
`@ExceptionHandler(Exception.class)`는 모든 예외에 매칭되므로 프레임워크가 올바른 상태 코드로
매핑할 기회가 사라진다.

| 위치 | 코드 |
|------|------|
| `GlobalExceptionHandler.java:41-47` | `@ExceptionHandler(Exception.class)` → 무조건 500 |

**실측 결과 (7개 케이스 전부 500):**

| 요청 | 실제 발생 예외 | 현재 | 올바른 응답 |
|------|---------------|------|------------|
| `GET /api/v1/payments/abc` | `MethodArgumentTypeMismatchException` | **500** | 400 |
| 깨진 JSON 본문 | `HttpMessageNotReadableException` | **500** | 400 |
| `{"type":"NOT_A_TYPE"}` (잘못된 enum) | `HttpMessageNotReadableException` | **500** | 400 |
| `POST /api/v1/payments/1` (메서드 불일치) | `HttpRequestMethodNotSupportedException` | **500** | 405 |
| `GET /api/v1/does-not-exist` | `NoResourceFoundException` | **500** | 404 |
| 웹훅에 깨진 JSON | `StreamReadException` | **500** | 400 |
| 웹훅 `data` 필드 누락 | `NullPointerException` | **500** | 200 (E-3 참고) |

**영향:**

- 클라이언트 입력 실수가 전부 "서버 내부 오류"로 보여 디버깅이 불가능함
- 운영 중 `log.error` + stacktrace가 정상적인 400급 요청으로 쌓여 **진짜 장애를 가린다**
- Swagger에 문서화한 400/404 응답과 실제 동작이 불일치

**수정 방향:**

`ErrorCode`에 누락된 코드 추가:
```java
ENDPOINT_NOT_FOUND(HttpStatus.NOT_FOUND, "요청한 리소스를 찾을 수 없습니다."),
METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 HTTP 메서드입니다."),
UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "지원하지 않는 Content-Type입니다."),
```

`GlobalExceptionHandler`에 구체 핸들러 추가 (Spring은 가장 구체적인 핸들러를 선택하므로
catch-all과 공존 가능):
```java
@ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
public ResponseEntity<ErrorResponse> handleBadRequest(Exception e) {
    log.warn("Bad request: {}", e.getClass().getSimpleName());
    return toResponse(ErrorCode.INVALID_INPUT);
}

@ExceptionHandler(NoResourceFoundException.class)
public ResponseEntity<ErrorResponse> handleNotFound(NoResourceFoundException e) {
    return toResponse(ErrorCode.ENDPOINT_NOT_FOUND);
}

@ExceptionHandler(HttpRequestMethodNotSupportedException.class)
public ResponseEntity<ErrorResponse> handleMethodNotAllowed(HttpRequestMethodNotSupportedException e) {
    return toResponse(ErrorCode.METHOD_NOT_ALLOWED);
}

@ExceptionHandler(HttpMediaTypeNotSupportedException.class)
public ResponseEntity<ErrorResponse> handleMediaType(HttpMediaTypeNotSupportedException e) {
    return toResponse(ErrorCode.UNSUPPORTED_MEDIA_TYPE);
}
```

> `ResponseEntityExceptionHandler`를 상속하는 방법도 있으나, 기본 응답이 `ProblemDetail`로
> 바뀌어 `ErrorResponse` 규약을 깨뜨린다. `handleExceptionInternal`을 전부 오버라이드해야 하므로
> 위의 구체 핸들러 추가가 더 낮은 비용이다.

---

### E-2 결제 PROCESSING 교착 — 해당 주문은 영구히 결제 불가

- [x] **(1) 게이트웨이 조회 Tx1 이동 — 수정 완료**
- [ ] **(2) PROCESSING 정합화(reconciliation) — 미착수 (별도 과제)**

**현상:**

`pay()`는 Tx1에서 PROCESSING을 커밋한 뒤 PG를 호출한다. 타임아웃 시 PROCESSING을 유지하는 것은
`COMPENSATION.md`의 의도된 설계이지만, **복구 경로가 코드에 존재하지 않는다.**

| 위치 | 코드 |
|------|------|
| `PaymentService.java:50-85` | Tx1 — PROCESSING 저장 후 커밋 |
| `PaymentService.java:105-109` | transient error → PROCESSING 유지, 504 반환 |
| `PaymentService.java:65-67` | 재시도 시 `findByOrderId` 존재 → `PAYMENT_ALREADY_EXISTS` |
| `schema.sql` | `UNIQUE KEY uq_payments_order_id (order_id)` → 신규 행 삽입도 불가 |

**시나리오:**
```
1. pay() Tx1 커밋          → payments(order_id=10, status=PROCESSING)
2. PG 호출 타임아웃         → 504 응답, PROCESSING 유지
3. 사용자 재결제 시도       → findByOrderId(10) 존재 → 409 PAYMENT_ALREADY_EXISTS
4. 신규 payment 행 삽입     → uq_payments_order_id 위반으로 불가
→ 운영자가 DB를 직접 수정하지 않으면 주문 10은 결제할 방법이 없다
```

**같은 교착을 만드는 추가 경로:**

| 경로 | 문제 |
|------|------|
| `PaymentService.java:88-90` | `getGateway()`가 `UNSUPPORTED_PAYMENT_GATEWAY`를 던지면 **PG를 호출조차 안 한 확정 실패**인데 PROCESSING으로 남는다 (FAILED로 떨어뜨릴 수 있음) |
| Tx1 ↔ Tx2 사이 | JVM 종료·배포가 끼어들면 PROCESSING이 영구 잔존 |

**수정 방향:**

(1) 게이트웨이 조회를 Tx1 안으로 이동 — PG 미호출 확정 실패가 PROCESSING을 남기지 않게 한다 (비용 작음):
```java
// Tx1 내부에서 미리 해석해 두면, 지원하지 않는 provider는 PROCESSING 저장 전에 걸러진다
PaymentGateway gateway = paymentGatewayFactory.getGateway(paymentMethod.getGatewayProvider());
```

(2) PROCESSING 정합화(reconciliation) 경로 도입 — **설계 결정 필요, 비용 큼**:
- 스케줄러로 일정 시간 이상 PROCESSING에 머문 건을 수집
- PG 상태 조회 API로 실제 승인 여부 확인 후 COMPLETED / FAILED로 확정
- FAILED 확정 시 재결제 허용 (또는 PROCESSING + 타임아웃 경과 건에 한해 재시도 허용)

이 경로가 없으면 타임아웃은 **항상 수동 개입**으로만 해소된다.

---

## [Major] 웹훅 (Webhook)

### E-3 웹훅 500 응답이 PG사 무한 재시도를 유발

- [x] **수정 완료** — `TossWebhookService` null 가드 + `WebhookController` 역직렬화 실패 흡수.

**현상:**

재시도해도 절대 성공할 수 없는 요청에 5xx를 반환해 PG사가 계속 재시도한다.
이는 코드에 직접 명시된 정책과 모순된다.

| 위치 | 문제 |
|------|------|
| `TossWebhookService.java:31,37` | `payload.getData().getOrderId()` — `data`가 null이면 **NPE** |
| `WebhookController.java:153` | `objectMapper.readValue(rawBody, payloadType)` — 깨진 JSON이면 파싱 예외 |
| `TossWebhookService.java:40` | 정책 주석: *"재시도해도 결과가 달라지지 않으므로 200으로 응답해 PG 재시도를 막는다"* |

**Toss만 취약한 이유:**

나머지 4개 PG사는 평평한 필드를 쓰므로 `Long.parseLong(null)`이
`NumberFormatException`을 던져 **기존 catch에 걸린다**. Toss만 중첩 구조(`data.orderId`)여서
필드 접근 시점에 NPE가 발생한다.

| PG사 | 접근 코드 | null 안전 |
|------|-----------|----------|
| TOSS | `payload.getData().getOrderId()` | ❌ NPE |
| KAKAO | `payload.getPartnerOrderId()` | ✅ NumberFormatException |
| NICE | `payload.getOrderId()` | ✅ |
| NAVER | `payload.getMerchantPayKey()` | ✅ |
| PAYCO | `payload.getOrderNo()` | ✅ |

**수정 방향:**

`TossWebhookService`에 null 가드 추가:
```java
if (payload.getData() == null) {
    log.warn("Webhook from TOSS ignored: data field missing");
    return;
}
```

`WebhookController.handleWebhook()`에서 역직렬화 실패를 흡수 — 처리 불가 payload는
재시도 대상이 아니므로 200으로 응답:
```java
T payload;
try {
    payload = objectMapper.readValue(rawBody, payloadType);
} catch (Exception e) {
    log.warn("Webhook payload unparseable provider={} — ignored", provider);
    return ResponseEntity.ok().build();
}
handler.accept(payload);
```

---

### E-4 웹훅이 취소된 주문을 되살리고, 취소 웹훅은 영구 실패

- [x] **수정 완료** — `OrderService.confirmIfNotCancelled()` 신설, 웹훅 5개의 호출 10곳을 멱등 버전으로 교체.

**현상 (1) — 취소된 주문 부활:**

`Order.confirm()`은 상태 검증 없이 무조건 CONFIRMED로 전이한다. 5개 웹훅 서비스 전부
`orderService.confirm(orderId)`를 호출하므로, **CANCELLED 주문이 늦게 도착한 DONE 웹훅으로
CONFIRMED가 된다.**

`PaymentService.java:58`에는 *"PENDING 주문만 결제 가능 — 취소된 주문이 결제 성공 시
confirm()으로 되살아나는 것을 막는다"*는 주석과 함께 가드가 있는데, **웹훅 경로에는 그 방어가 없다.**

| 위치 | 코드 |
|------|------|
| `Order.java:65-67` | `confirm()` — 상태 검증 없이 무조건 전이 |
| `TossWebhookService.java:52` | `orderService.confirm(orderId)` |
| `KakaoPayWebhookService.java:47` | 동일 |
| `NicePayWebhookService.java:58` | 동일 |
| `NaverPayWebhookService.java:47` | 동일 |
| `PaycoWebhookService.java:53` | 동일 |

**현상 (2) — 취소 웹훅 영구 실패:**

취소 웹훅은 `orderService.cancel(orderId)`를 호출하는데, 주문이 이미 CANCELLED면
`ORDER_ALREADY_CANCELLED`를 던진다. 웹훅 핸들러 전체가 `@Transactional`이므로
`payment.cancel()`까지 롤백되고 400이 나가서, PG가 재시도해도 매번 같은 실패를 반복한다.

정확히 이 상황을 위해 만든 `cancelIfNotCancelled()`가 이미 존재하는데 웹훅 경로가 사용하지 않는다.

| 위치 | 코드 |
|------|------|
| `OrderService.java:101-103` | `cancel()` — 이미 CANCELLED면 예외 |
| `OrderService.java:116-125` | `cancelIfNotCancelled()` — 멱등 처리용으로 이미 구현되어 있음 |
| `TossWebhookService.java:61` 외 4건 | `orderService.cancel(orderId)` 호출 |

**시나리오:**
```
1. 사용자가 결제 취소     → payment=CANCELLED, order=CANCELLED
2. PG 취소 웹훅 도착      → payment.getStatus()==CANCELLED 이므로 스킵 (정상)
3. 그런데 payment만 PROCESSING이고 order는 CANCELLED인 경우:
   payment.cancel() 실행 → orderService.cancel() 에서 ORDER_ALREADY_CANCELLED
   → 트랜잭션 롤백, payment 여전히 PROCESSING, 400 응답
   → PG 재시도 → 무한 반복
```

**수정 방향:**

웹훅 경로의 `cancel()` 호출을 멱등 버전으로 교체 (5개 서비스):
```java
orderService.cancelIfNotCancelled(orderId);
```

`confirm()`에도 동일한 멱등·방어 로직 도입 — CANCELLED 주문은 되살리지 않는다.
메서드명은 기존 `cancelIfNotCancelled`와 짝을 이루도록 `confirmIfNotCancelled`로 한다:
```java
// OrderService
@Transactional
public void confirmIfNotCancelled(Long orderId) {
    Order order = findById(orderId);
    if (order.getStatus() == OrderStatus.CANCELLED) {
        log.warn("Order already cancelled, confirm skipped orderId={}", orderId);
        return;
    }
    order.confirm();
    log.info("Order confirmed orderId={}", orderId);
}
```

> `PaymentService.pay()`의 `orderService.confirm()` 호출(`PaymentService.java:97`)은 **의도적으로
> 변경하지 않았다.** Tx1의 PENDING 검증이 1차 방어를 하지만, Tx1 커밋 후 PG 승인 사이에 사용자가
> `cancelByUser`로 주문을 취소하면 동일한 부활이 발생한다. 이 경우는 "PG 승인 완료 + 주문 취소"라는
> 실질적 충돌이므로 단순히 confirm을 건너뛰면 환불되지 않은 결제가 남는다 — 환불 정책 결정이
> 필요해 E-2(2) reconciliation 과제와 함께 다루는 것이 맞다.

---

## [Major] 인증 (Authentication)

### E-5 필터에서 던지는 예외는 GlobalExceptionHandler가 잡지 못함

- [x] **수정 완료** — `JwtAuthenticationFilter`에 `UsernameNotFoundException` catch 추가.

**현상:**

`JwtAuthenticationFilter`는 `BusinessException`만 catch하지만, `CustomUserDetailsService`는
Spring Security 표준 예외인 `UsernameNotFoundException`을 던진다. 이 예외는 필터 밖으로
전파되고, 필터는 DispatcherServlet **외부**이므로 `@RestControllerAdvice`가 적용되지 않아
컨테이너 기본 500 HTML 페이지가 반환된다 — JSON 응답 규약도 깨진다.

| 위치 | 코드 |
|------|------|
| `JwtAuthenticationFilter.java:63` | `catch (BusinessException e)` — `UsernameNotFoundException` 미포함 |
| `CustomUserDetailsService.java:29` | `orElseThrow(() -> new UsernameNotFoundException(...))` |

**시나리오:**
```
유효한 토큰 보유 → 그 사이 사용자 행이 DB에서 삭제됨
→ loadUserById() 에서 UsernameNotFoundException
→ 필터 밖으로 전파 → 500 HTML (401 JSON 이어야 함)
```

**수정 방향:**
```java
} catch (BusinessException e) {
    // 기존 처리
} catch (UsernameNotFoundException e) {
    log.warn("JWT authentication failed: user not found uri={}", request.getRequestURI());
    SecurityContextHolder.clearContext();
    writeErrorResponse(response, ErrorCode.INVALID_TOKEN);
    return;
}
```

> `UsernameNotFoundException` 메시지에 이메일·ID가 들어가므로 로그로 내보내지 않는다
> (`REVIEW_FINDINGS.md` M-2와 동일한 사유).

---

## [Minor] 동시성 (Concurrency)

### E-6 DataIntegrityViolationException 처리가 pay()에만 존재

- [ ] **수정 완료**

**현상:**

`UserService.register()`는 `existsByEmail` 확인 후 `save`하는 비원자적 구조다.
동시 요청이 둘 다 검사를 통과하면 `uq_users_email` 제약에서 충돌해
`DataIntegrityViolationException`이 500으로 노출된다 — 409 `EMAIL_ALREADY_EXISTS`여야 한다.

| 위치 | 코드 |
|------|------|
| `UserService.java:38-45` | `existsByEmail` → `save` (비원자적) |
| `schema.sql` | `UNIQUE KEY uq_users_email (email)` |
| `PaymentService.java:81` | 동일 패턴에 대한 방어가 **여기만** 구현되어 있음 |

**수정 방향:**

전역 핸들러로 일괄 처리 — 개별 서비스마다 try/catch를 추가하는 것보다 누락 위험이 적다:
```java
@ExceptionHandler(DataIntegrityViolationException.class)
public ResponseEntity<ErrorResponse> handleDataIntegrityViolation(DataIntegrityViolationException e) {
    log.warn("Data integrity violation: {}", e.getMostSpecificCause().getMessage());
    return toResponse(ErrorCode.RESOURCE_CONFLICT); // 409
}
```

> 전역 핸들러를 추가해도 `PaymentService.java:81`의 기존 catch는 유지한다 —
> 그쪽은 `PAYMENT_ALREADY_EXISTS`라는 더 구체적인 코드를 반환하기 때문이다.

---

## [Minor] 방어적 코드 (Defensive)

### E-7 페이징 재조회 사이 삭제 시 null 원소 혼입

- [ ] **수정 완료 / 또는 의도적 보류**

**현상:**

`findByUserId`는 ID 목록 확정 후 `findByIdInWithItems`로 재조회하는 2단계 구조다.
두 쿼리 사이에 주문이 삭제되면 `ordersWithItems::get`이 null을 반환하고,
`Stream.toList()`는 null을 허용하므로 `PageImpl`에 null이 섞여 응답 매핑 시 NPE가 된다.

| 위치 | 코드 |
|------|------|
| `OrderService.java:47-50` | `ids.stream().map(ordersWithItems::get).toList()` |

**현재 도달 가능성: 없음** — 주문 삭제 API가 존재하지 않는다.
주문 삭제 기능이나 데이터 정리 배치가 추가되면 활성화되는 잠재 결함이다.

**수정 방향:**
```java
List<Order> content = ids.stream()
        .map(ordersWithItems::get)
        .filter(Objects::nonNull)
        .toList();
```

---

### E-8 JWT 설정 오류 시 기동 실패 메시지가 불친절

- [ ] **수정 완료 / 또는 의도적 보류**

**현상:**

`JwtTokenProvider` 생성자에서 `Decoders.BASE64.decode(secret)`는 Base64가 아니면
`DecodingException`, `Keys.hmacShaKeyFor()`는 키가 256비트 미만이면 `WeakKeyException`을 던진다.

| 위치 | 코드 |
|------|------|
| `JwtTokenProvider.java:34` | `Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret))` |

**평가: 조치 우선순위 낮음.** 기동 시점에 즉시 실패(fail-fast)하므로 운영 중 장애로는
이어지지 않는다. `application-prod.properties`가 이미 `${JWT_SECRET}` 플레이스홀더로
환경 변수 미주입 시 기동을 막고 있어 1차 방어도 존재한다.
다만 "잘못된 형식"과 "너무 짧은 키"를 구분하는 메시지가 있으면 배포 시 진단이 빨라진다.

---

## 양호한 항목 (Pass)

| 항목 | 근거 |
|------|------|
| `BusinessException` 매핑 | `ErrorCode` → `HttpStatus` 일원화, `GlobalExceptionHandler`에서 일관 처리 |
| Bean Validation 매핑 | `MethodArgumentNotValidException` 핸들러가 필드명 + 메시지로 400 반환 |
| 게이트웨이 어댑터 예외 격리 | 5개 어댑터 전부 `catch (Exception)` 으로 `PaymentGatewayResult`로 변환 — PG 예외가 서비스로 누출되지 않음 |
| transient / permanent 오류 구분 | `PaymentGatewayResult.transientFailure()` 로 504와 502를 구분 (`COMPENSATION.md`) |
| HTTP 타임아웃 설정 | `GatewayHttpClientFactory` — connect/read 타임아웃 양쪽 지정 |
| 웹훅 멱등성 (payment 측) | 5개 PG사 모두 `payment.getStatus()` 중복 체크 구현 |
| 알 수 없는 주문 웹훅 | `findByOrderId` 없으면 200 반환으로 PG 재시도 차단 |
| 서명 검증 실패 | `MessageDigest.isEqual` 타이밍 공격 방어 + 401 반환 |
| 민감 정보 로그 | 예외 로그에 비밀번호·카드번호·토큰 값 미포함 |

---

## 우선순위 요약

| 항목 | 우선순위 | 비용 | 파일 | 상태 |
|------|----------|------|------|------|
| E-1 프레임워크 예외 500 | **Critical** | 작음 | `GlobalExceptionHandler.java`, `ErrorCode.java` | ✅ 완료 |
| E-2(1) 게이트웨이 조회 Tx1 이동 | **Critical** | 작음 | `PaymentService.java` | ✅ 완료 |
| E-2(2) PROCESSING 정합화 | **Critical** | **큼** | (신규) 스케줄러 + PG 상태조회 | ⬜ 별도 과제 |
| E-3 웹훅 500 → 무한 재시도 | **Major** | 작음 | `TossWebhookService.java`, `WebhookController.java` | ✅ 완료 |
| E-4 주문 부활 / 취소 영구 실패 | **Major** | 작음 | 웹훅 서비스 5개, `OrderService.java` | ✅ 완료 |
| E-5 필터 예외 누락 | **Major** | 작음 | `JwtAuthenticationFilter.java` | ✅ 완료 |
| E-6 DataIntegrityViolation | Minor | 작음 | `UserService.java:38-45`, `GlobalExceptionHandler.java` | ⬜ |
| E-7 페이징 null 혼입 | Minor (잠재) | 작음 | `OrderService.java:47-50` | ⬜ |
| E-8 JWT 설정 오류 메시지 | Minor | 작음 | `JwtTokenProvider.java:34` | ⬜ |

**잔여 작업:** E-6 → E-7 → E-8 → E-2(2)

E-2(2)는 스케줄러 도입과 PG 상태 조회 API 연동이 필요해 성격이 다르므로 별도 과제로 분리한다.
`PaymentService.pay()`의 confirm 부활 경로(E-4 하단 주석 참고)도 환불 정책 결정이 필요하므로
이 과제에 함께 포함한다.

---

## 회귀 테스트

E-1·E-3의 실측 케이스는 `src/test/java/org/paybridge/integration/ExceptionMappingTest.java`로
승격되어 있다 (8개 케이스: 400 × 3, 404, 405, 415, 웹훅 200 × 2).

```bash
JAVA_HOME=/c/Users/leeuigang/.jdks/graalvm-jdk-17.0.12 \
  ./gradlew.bat test --tests "org.paybridge.integration.ExceptionMappingTest"
```

E-4의 상태 가드는 `OrderServiceTest`의 `confirmIfNotCancelled_*` 3개 테스트가 검증한다.
웹훅 5개 서비스 테스트도 멱등 메서드 호출을 검증하도록 갱신되었다.

전체 실행:
```bash
JAVA_HOME=/c/Users/leeuigang/.jdks/graalvm-jdk-17.0.12 ./gradlew.bat test
```
