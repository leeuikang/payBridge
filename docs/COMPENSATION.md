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
상태 확인              실패 시 502 반환          + orderService.cancel()
orderId 캡처                                    즉시 커밋 (불일치 방지)
```

**기존 방식의 문제 해결:** Tx2 내에서만 DB 변경이 일어나므로,
PG 취소 성공 후 DB 업데이트가 단일 트랜잭션으로 원자적으로 커밋됩니다.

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
