# 서비스 정책

코드에 구현된 비즈니스 규칙과 운영 정책을 정리합니다.
변경 시 코드와 이 문서를 함께 수정해야 합니다.

---

## 인증 / 보안

### JWT 토큰 정책

| 항목 | 값 | 설명 |
|------|-----|------|
| Access Token 유효 시간 | 10분 (600,000ms) | API 호출 시 사용 |
| Refresh Token 유효 시간 | 1시간 (3,600,000ms) | Access Token 재발급용 |
| 알고리즘 | HMAC-SHA256 (HS256) | `jwt.secret` Base64 키 사용 |
| 토큰 구분 클레임 | `type`: `"access"` \| `"refresh"` | 일반 API는 `access`만, `/api/v1/auth/refresh`는 `refresh`만 허용 (상호 대체 사용 차단) |

- Access Token이 만료되면 Refresh Token으로 `/api/v1/auth/refresh` 호출
- Refresh Token이 만료되면 재로그인 필요
- 토큰 탈취에 대한 별도 블랙리스트 없음 — 유효 시간 기반 만료에 의존
- `/api/v1/auth/refresh`는 매 호출마다 사용자를 재조회해 활성 상태(`isActive()`)를 확인함 — 비활성화된 계정은 갱신 불가
- **배포 주의**: `type` 클레임은 이 정책 도입 이후 발급된 토큰에만 존재함. 배포 시점에 이미 발급되어 있던 토큰(특히 최대 1시간까지 유효한 Refresh Token)은 `type` 클레임이 없어 `INVALID_TOKEN`으로 즉시 거부되며, 해당 사용자는 재로그인이 필요함. Access Token은 최대 10분 이내 자연 만료되므로 영향이 제한적임.

### 비밀번호 정책

- 최소 8자 이상 (`@Size(min = 8)`)
- BCrypt로 암호화하여 저장 (평문 저장 금지)
- 비밀번호 변경 기능 미구현 (현재는 가입 시 한 번만 설정)

### URL 접근 권한

| 경로 | 인증 필요 여부 |
|------|---------------|
| `POST /api/v1/users` | 불필요 (회원가입) |
| `/api/v1/auth/**` | 불필요 (로그인, 토큰 갱신) |
| `/api/v1/webhooks/**` | 불필요 (HMAC 서명으로 별도 검증) |
| `/swagger-ui/**`, `/v3/api-docs/**` | `local` 프로파일에서만 불필요 — 그 외 프로파일은 인증 필요 |
| `/h2-console/**` | `local` 프로파일에서만 불필요 — 그 외 프로파일은 인증 필요 |
| 그 외 모든 경로 | 필요 (JWT Bearer Token) |

### 소유권 검증

모든 리소스 접근은 본인 소유 여부를 Service 레이어에서 검증합니다.
위반 시 `403 ACCESS_DENIED` 반환.

| 리소스 | 검증 방식 |
|--------|-----------|
| 주문 (Order) | `order.user.id == 인증된 userId` |
| 결제 (Payment) | `payment.paymentMethod.user.id == 인증된 userId` |
| 결제수단 (PaymentMethod) | `paymentMethod.user.id == 인증된 userId` |
| 사용자 프로필 (User) | `targetUserId == 인증된 userId` |

---

## 사용자

### 가입 정책
- 이메일은 시스템 전체에서 유일해야 함 (중복 시 `409 EMAIL_ALREADY_EXISTS`)
- 이메일, 이름, 비밀번호(최소 8자) 필수

### 비활성화 정책
- 비활성화는 논리 삭제 (`active = false`) — 데이터 유지
- 본인 계정만 비활성화 가능
- 비활성화된 계정으로 로그인 가능 여부: 현재 별도 차단 로직 없음

---

## 주문

### 상태 흐름

```
PENDING
  │
  ├─[confirmByUser / 결제 완료]─► CONFIRMED
  │                                   │
  │                            [startShipping]
  │                                   │
  │                                SHIPPING
  │                                   │
  │                               [complete]
  │                                   │
  │                               DELIVERED
  │
  └─[cancelByUser / 결제 취소]─► CANCELLED
```

### 주문 생성 정책
- 주문 금액(`totalAmount`)은 각 항목의 `quantity × unitPrice` 합산으로 자동 계산 — 클라이언트가 직접 전달 불가
- 주문 항목(OrderItem)이 하나 이상 필요
- 주문자 ID는 `@AuthenticationPrincipal`에서 추출 — 요청 Body로 전달 불가

### 주문 취소 정책
- 이미 `CANCELLED` 상태인 주문은 재취소 불가 (`400 ORDER_ALREADY_CANCELLED`)
- 결제 취소 시 연동된 주문도 자동으로 `CANCELLED` 처리

---

## 결제

### 상태 흐름

```
PROCESSING
  │
  ├─[PG사 승인 성공]──────────────► COMPLETED ──[환불 요청]──► REFUND_REQUESTED ──► REFUNDED
  │                                                                (수동 처리)
  ├─[PG사 명확한 실패: 카드 거절 등]► FAILED
  │
  ├─[PG사 타임아웃/연결 불가]───────► PROCESSING 유지 (504 반환, 운영팀 수동 확인)
  │
  └─[취소 요청]──────────────────► CANCELLED
```

### 결제 처리 정책
- `PENDING` 상태인 주문만 결제 가능 (그 외 `400 ORDER_NOT_PAYABLE`) — 취소·확정된 주문에 대한 결제를 차단해 `CANCELLED` 주문이 결제 성공 시 `CONFIRMED`로 되살아나는 것을 방지
- 결제 요청 시 금액(`amount`)이 주문 금액(`order.totalAmount`)과 일치해야 함 (불일치 시 `400 INVALID_PAYMENT_AMOUNT`)
- 결제 성공 시 주문 상태 자동 `CONFIRMED`
- 결제 실패 (카드 거절 등 명확한 실패) 시 Payment 상태 `FAILED`로 기록 후 `502 PAYMENT_GATEWAY_ERROR` 반환
- 결제 실패 (타임아웃/연결 불가 등 일시적 오류) 시 Payment 상태 `PROCESSING` 유지 후 `504 PAYMENT_GATEWAY_TIMEOUT` 반환 — PG 처리 여부 불명확, 운영팀 수동 확인 필요
- 하나의 주문에 하나의 결제만 가능 (`order_id UNIQUE`) — `PROCESSING` 상태 결제 존재 시 재결제 불가
- 결제수단의 소유자와 주문자가 일치해야 함 (각각 소유권 검증)
- **트랜잭션 분리**: PROCESSING 저장(Tx1) → PG API 호출(트랜잭션 외부) → 결과 반영(Tx2) — DB 커넥션 미점유

### 취소 정책
- `COMPLETED` 상태인 결제는 취소 불가 (`400 PAYMENT_ALREADY_COMPLETED`)
- `CANCELLED` 상태인 결제는 재취소 불가 (`400 PAYMENT_ALREADY_CANCELLED`)
- 취소 성공 시 연동된 주문도 자동으로 `CANCELLED` 처리 — 이미 취소된 주문이면 예외 없이 통과(`OrderService.cancelIfNotCancelled`). PG 취소 성공 이후이므로 여기서 예외를 던지면 PG·DB 불일치가 발생
- PG사 취소 API 호출 실패 시 결제 상태 변경 없음 (`502 PAYMENT_GATEWAY_ERROR`)
- 취소 사유: 고정값 `"사용자 요청 취소"` (`GatewayConstants.DEFAULT_CANCEL_REASON`)
- **트랜잭션 분리**: 상태 검증(Tx1) → PG 취소 API 호출(트랜잭션 외부) → DB 업데이트(Tx2) — PG·DB 불일치 방지

### 환불 정책
- `COMPLETED` 상태인 결제만 환불 요청 가능 (그 외 `400 PAYMENT_REFUND_NOT_ALLOWED`)
- 환불 요청(`REFUND_REQUESTED`) 이후 실제 환불 처리(`REFUNDED`)는 수동 운영 처리 (자동화 미구현)

---

## 결제수단

### 등록 정책
- 카드번호는 마스킹 처리 후 저장 (끝 4자리만 노출, 나머지 `*` 처리)
- 지원 PG사: `TOSS`, `KAKAO`, `NICE`, `NAVER`, `PAYCO`
- 동일 사용자가 여러 결제수단 등록 가능

### 기본 결제수단 정책
- 한 사용자당 기본 결제수단은 하나만 가능
- 새로운 결제수단을 기본으로 설정하면 기존 기본 결제수단은 자동 해제
- 등록 시 `isDefault: true`를 전달하면 즉시 기본으로 설정

---

## 결제 게이트웨이 (PG사)

### 세금 정책
- 기본 면세 금액: `0원` (`GatewayConstants.DEFAULT_TAX_FREE_AMOUNT = 0`)
- 과세 금액: `총 결제금액 - 면세 금액 = 전액 과세` (PAYCO, NAVER의 경우 별도 전달)

### 게이트웨이 에러 처리
- PG사 API 호출 중 `BusinessException` → 해당 에러 코드 그대로 반환
- PG사 API 호출 중 기타 예외 → `GATEWAY_UNAVAILABLE` 에러 반환

### PG사별 특이 정책

| PG사 | charge 특이 사항 | cancel 특이 사항 |
|------|-----------------|-----------------|
| TOSS | `paymentKey`, `orderId`, `amount` 전달 | `paymentKey` 기준 취소 |
| KAKAO | `gatewayPaymentKey` = `"{tid}:{pg_token}"` 형식 파싱 | `tid`만 추출하여 취소 |
| NICE | `paymentKey`(tid)를 URL 경로로 전달 | `paymentKey` 기준 취소 |
| NAVER | `merchantPayKey`(orderId), `merchantUserKey`(userId) 전달 | 금액 기준 취소 |
| PAYCO | `orderNo`(paymentKey), 과세/면세 금액 분리 전달 | `orderNo` 기준 취소 |

---

## 웹훅

### 서명 검증 정책
- HMAC-SHA256 방식, `{PG사}.api.webhook-secret-key`를 키로 사용
- **`webhook-secret-key`가 비어 있으면 검증 생략** (로컬/개발 환경 편의용)
- 서명 불일치 시 `401 UNAUTHORIZED` 반환, 처리 없음

### 멱등성 정책
- 이미 `COMPLETED` 상태인 결제에 완료 웹훅이 다시 오면 무시 (중복 처리 방지)
- 이미 `CANCELLED` 상태인 결제에 취소 웹훅이 다시 오면 무시

### 무시 정책 (모두 WARN 로그 + 200 응답)
웹훅을 4xx/5xx로 응답하면 PG사가 재시도 큐에 넣으므로, **재시도해도 결과가 달라지지 않는 상황은 전부 200으로 응답**한다.

| 케이스 | 처리 |
|--------|------|
| orderId 필드가 숫자로 파싱 불가 | 무시 |
| 우리 시스템에 없는 주문 (결제 정보 없음) | 무시 |
| 알 수 없는 eventType / status | 무시 |
| 이미 처리된 이벤트 (멱등성) | 무시 |
| 완료 이벤트의 금액이 DB 결제 금액과 불일치 | 무시 (NICE·PAYCO만 해당) |

### 금액 검증 정책
- 완료 이벤트 처리 전 페이로드 금액과 `payment.amount`를 대조한다 — 서명 검증이 생략되는 환경(secret key 미설정)의 마지막 방어선
- **적용 범위: NICE(`amount`), PAYCO(`totalAmt`)** — 두 PG사의 페이로드 DTO에만 금액 필드가 존재
- TOSS·KAKAO·NAVER는 페이로드 DTO에 금액 필드가 없어 미적용. 각 PG사 실제 웹훅 스펙을 확인해 DTO에 필드를 추가한 뒤 함께 적용해야 한다
- 파싱 실패해도 `200 OK` 반환 — PG사 재전송 방지

### PG사별 웹훅 처리 상태

| PG사 | 완료 이벤트 | 취소 이벤트 | 추가 검증 |
|------|------------|------------|----------|
| TOSS | `STATUS_DONE` | `STATUS_CANCELED` | `eventType = PAYMENT_STATUS_CHANGED` 확인 |
| KAKAO | `SUCCESS_PAYMENT` | `CANCEL_PAYMENT` | — |
| NICE | `PAID` | `CANCELLED` | `resultCode = 0000` 확인 |
| NAVER | `PAYMENT_COMPLETED` | `PAYMENT_CANCELLED` | — |
| PAYCO | `PAYMENT_COMPLETE` | `PAYMENT_CANCEL` | — |
