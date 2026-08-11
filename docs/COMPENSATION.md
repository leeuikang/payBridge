# 요청 실패 보상 패턴 (Compensation Pattern)

결제 시스템에서 외부 PG API 호출과 DB 트랜잭션은 원자적으로 묶일 수 없습니다.
이 문서는 각 실패 시나리오를 정의하고, 코드에 적용된 보상 패턴을 설명합니다.

---

## 1. 문제 정의

### 1.1 기존 구조의 문제점

**`@Transactional` 내부에서 PG API 호출 시 발생하는 위험:**

| 시나리오 | PG 상태 | DB 상태 | 결과 |
|---------|--------|--------|------|
| PG 성공 → DB 커밋 성공 | 결제됨 | COMPLETED | ✓ 정상 |
| PG 성공 → DB 커밋 실패 | 결제됨 | (없음) | ✗ 결제됐지만 기록 없음 |
| PG 타임아웃 → FAILED 기록 | 불명확 | FAILED | ✗ 이중 청구 위험 |
| PG 실패 (카드 거절) | 미처리 | FAILED | ✓ 정상 |

**핵심 문제:** 네트워크 타임아웃은 PG의 실제 처리 여부를 알 수 없는 "불명확 실패"입니다.
이를 명확한 실패(FAILED)로 처리하면 사용자가 재시도 시 이중 청구될 수 있습니다.

### 1.2 취소 원자성 문제

```
PG 취소 API 성공  →  [DB 트랜잭션 내 예외]  →  트랜잭션 롤백
     ↓                                              ↓
PG: 취소됨                                    DB: PROCESSING 유지
                     → 불일치 발생
```

---

## 2. 구현된 보상 패턴

### 2.1 ✅ `pay()` — 트랜잭션 분리 패턴

**원칙:** PG API 호출은 DB 트랜잭션 밖에서 실행. DB 커넥션을 외부 API 대기 시간 동안 점유하지 않음.

```
Tx1 (커밋)              트랜잭션 외부                 Tx2 (커밋)
────────────────        ─────────────────────        ──────────────────────
검증 + PROCESSING  →    PG API 호출               →  결과 반영
저장 및 커밋             (DB 커넥션 미점유)             COMPLETED 또는 FAILED
```

**구현 방식:** `TransactionTemplate`을 사용해 두 트랜잭션의 경계를 명시적으로 분리.
`@Transactional` 프록시 메서드의 self-invocation 제약을 우회.

### 2.2 ✅ 오류 유형 구분 (transientError)

어댑터에서 PG API 오류를 두 종류로 구분:

```
PG API 오류
├── BusinessException (명확한 실패: 카드 한도, 잔액 부족 등)
│     → PaymentGatewayResult.failure()  →  payment.fail()  →  FAILED 기록
│
└── Exception (타임아웃, 연결 거부, 서버 오류 등)
      → PaymentGatewayResult.transientFailure()  →  PROCESSING 유지  →  504 반환
```

**PROCESSING 유지의 의미:** PG의 실제 처리 여부가 불명확하므로,
운영팀이 PG사 조회 API로 확인 후 수동으로 상태를 업데이트해야 합니다.

### 2.3 ✅ `cancel()` — 분리 커밋으로 취소 원자성 확보

PG 취소 API 성공 후 즉시 별도 트랜잭션으로 DB 업데이트:

```
Tx1 (커밋)            트랜잭션 외부             Tx2 (커밋)
────────────────      ─────────────────        ───────────────────────────
소유권 검증        →   PG 취소 API          →   payment.cancel()
상태 확인              실패 시 502 반환          + orderService.cancelIfNotCancelled()
orderId 캡처                                    즉시 커밋 (불일치 방지)
```

**기존 방식의 문제 해결:** Tx2 내에서만 DB 변경이 일어나므로,
PG 취소 성공 후 DB 업데이트가 단일 트랜잭션으로 원자적으로 커밋됩니다.

**Tx2는 절대 예외를 던져서는 안 된다 (2026-08-11 수정):** Tx2는 PG 취소 API가 이미 성공한 뒤에
실행되므로, 여기서 예외가 발생하면 트랜잭션이 롤백되어 "PG는 취소됨 / DB는 PROCESSING"인
불일치가 남는다. 초기 구현은 Tx2에서 `orderService.cancel()`을 호출했는데, 이 메서드는 이미
`CANCELLED`인 주문에 대해 `ORDER_ALREADY_CANCELLED`를 던진다. 따라서 **사용자가 주문을 먼저
취소한 뒤 결제를 취소하면** 바로 그 불일치가 재현됐다.

```
주문 PENDING + 결제 PROCESSING
→ PATCH /orders/{id}/cancel    주문만 CANCELLED
→ PATCH /payments/{id}/cancel  Tx1 통과 → PG 취소 성공 → Tx2에서 예외 → 롤백
   결과: PG = 취소됨 / DB Payment = PROCESSING
```

Tx2의 주문 취소를 멱등 메서드 `OrderService.cancelIfNotCancelled()`로 교체해 해결했다. 이 시점의
주문 취소는 사용자 요청이 아니라 "결제 취소의 후속 반영"이므로, 이미 취소된 상태는 오류가 아니라
목표 상태 달성으로 본다. 사용자가 직접 호출하는 `cancelByUser()`는 기존대로 400을 반환한다.

> **설계 원칙**: PG 호출 성공 이후의 트랜잭션(Tx2)에 들어가는 로직은 전부 멱등해야 하며,
> 상태 검증으로 예외를 던지는 코드를 넣어서는 안 된다. 검증은 Tx1에서 끝내야 한다.

**참고 — `cancel()`은 왜 `transientFailure()`를 구분하지 않는가:** 5개 어댑터의 `cancel()`은
예외 발생 시 원인(타임아웃/연결 불가 vs 명확한 거절)과 무관하게 전부 `failure()`를 반환하고,
`PaymentService.cancel()`은 `!result.isSuccess()`이면 바로 `PAYMENT_GATEWAY_ERROR`(502)를 던진다.
`pay()`와 달리 의도적인 단순화다 — `cancel()`은 PG 호출이 성공한 경우에만 Tx2에서 DB를 변경하고
(`payment.cancel()` + `orderService.cancelIfNotCancelled()`), 실패든 타임아웃이든 Tx2 자체를 실행하지 않으므로
"불명확한 상태를 잘못된 확정 상태로 기록"할 위험이 애초에 없다. 즉 `pay()`에서 `transientFailure()`가
막아주는 문제(PROCESSING을 섣불리 FAILED로 확정)가 `cancel()`에는 발생하지 않는다.
다만 현재는 타임아웃과 명확한 거절을 모두 502로 응답하므로, 클라이언트/운영팀이 "재시도 가능한 지연"과
"확정된 실패"를 구분하지 못한다는 한계는 남아 있다. 이를 구분하려면 `transientFailure()` 도입 후
504로 분리 응답하는 것을 검토할 수 있으나, DB 상태 정합성 관점에서는 현재도 안전하다.

---

## 3. 결제 상태 전이 (변경 후)

```
PROCESSING
  │
  ├─[PG 승인 성공]──────────────────► COMPLETED ──[환불 요청]──► REFUND_REQUESTED
  │
  ├─[PG 명확한 실패: 카드 거절 등]──► FAILED
  │
  └─[PG 타임아웃/연결 불가]─────────► PROCESSING 유지
                                      (504 반환, 운영팀 수동 확인 필요)
```

---

## 4. ✅ 관련 에러 코드

| 에러 코드 | HTTP | 의미 | 결제 상태 |
|----------|------|------|----------|
| `PAYMENT_GATEWAY_ERROR` | 502 | PG 명확한 실패 | FAILED |
| `PAYMENT_GATEWAY_TIMEOUT` | 504 | PG 타임아웃/연결 불가 | PROCESSING 유지 |

---

## 5. 알려진 한계점 (미구현 — 의도적)

### 5.1 ⚠️ PROCESSING 상태에서 재결제 불가

타임아웃으로 PROCESSING이 유지되면:
- `payments.order_id UNIQUE` 제약으로 동일 주문에 새 결제 생성 불가
- 사용자는 "결제 실패"로 인식하지만 재시도 불가
- **운영 해결책:** 운영팀이 PG 조회 → 실제 결제됨이면 수동 COMPLETED 처리, 미결제면 수동 FAILED 처리

### 5.2 ⚠️ Tx1-Tx2 사이 취소 요청 경쟁

`pay()`의 Tx1(PROCESSING 저장)과 Tx2(결과 반영) 사이에 취소 요청이 들어올 수 있음.
현재 `cancel()`은 COMPLETED 상태만 차단하므로, PROCESSING 중 취소가 가능함.
이 경우 PG에서 이미 승인된 결제를 취소하는 흐름이 됨 (PG사 정책에 따라 처리).

### 5.3 ⚠️ Saga / Outbox 패턴 미적용

현재 구현은 단순 트랜잭션 분리. 분산 서비스 환경(마이크로서비스)이라면
Saga 패턴 또는 Outbox 패턴 도입이 필요합니다.

---

## 6. ✅ 로깅 정책 추가

| 시나리오 | 레벨 | 메시지 포함 정보 |
|---------|------|----------------|
| PG 타임아웃/연결 불가 | WARN | paymentId, orderId, errorCode, `manual review required` |
| PG 명확한 실패 | WARN | paymentId, orderId, errorCode |
| 취소 API 실패 | WARN (어댑터) | 에러 정보, PAYMENT_GATEWAY_ERROR 반환 |
