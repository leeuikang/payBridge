# 작업 순서 (TODO)

## 완료
- [x] `domain/constant/PaymentStatus` — 결제 상태 enum
- [x] `domain/constant/OrderStatus` — 주문 상태 enum
- [x] `domain/constant/PaymentMethodType` — 결제수단 타입 enum
- [x] `dto/request/` — 주문, 결제, 결제수단 Request DTO
- [x] `dto/response/` — 주문, 결제, 결제수단 Response DTO

---

## 1단계 — 도메인 엔티티 (`domain/`) ✅

의존성 없는 순수 Java 계층으로 가장 먼저 작성.

- [x] `domain/User.java`
- [x] `domain/Order.java`
- [x] `domain/OrderItem.java`
- [x] `domain/Payment.java`
- [x] `domain/PaymentMethod.java`

---

## 2단계 — 인프라 설정 (`config/`, `resources/`) ✅

DB 연결 및 JPA 설정. 엔티티 작성 후 바로 진행.
테이블 구조는 [`docs/DATABASE.md`](DATABASE.md) 참고.

- [x] `build.gradle` — spring-boot-starter-data-jpa, H2 의존성 추가
- [x] `resources/schema.sql` — DDL (DATABASE.md 기준)
- [x] `application.properties` — DB, JPA, 프로파일 설정
- [x] `config/JpaConfig.java` — JPA Auditing 설정

---

## 3단계 — 레포지토리 (`repository/`) ✅

엔티티 기반으로 작성.

- [x] `repository/UserRepository.java`
- [x] `repository/OrderRepository.java` — findByIdWithUser, findByIdWithDetails, findByIdInWithItems JOIN FETCH 쿼리 포함 (2026-08-07: findByUserIdWithItems → 페이지네이션 도입으로 findByUserId(Pageable) + findByIdInWithItems 2단계로 교체)
- [x] `repository/PaymentRepository.java` — findByIdWithUser JOIN FETCH 쿼리 포함 (2026-08-11: 미사용 findByIdWithPaymentMethod, findByStatus 제거)
- [x] `repository/PaymentMethodRepository.java`

---

## 4단계 — 예외 처리 (`exception/`) ✅

서비스 작성 전에 예외 구조 확립.

- [x] `exception/ErrorCode.java` — 에러 코드 enum (HTTP 상태 + 메시지)
- [x] `exception/BusinessException.java`
- [x] `exception/ErrorDetail.java`
- [x] `exception/ErrorResponse.java`
- [x] `exception/GlobalExceptionHandler.java` — `@Slf4j` 포함, 미처리 예외 ERROR 로깅

---

## 5단계 — 서비스 (`service/`) ✅

핵심 비즈니스 로직 구현.

- [x] `service/UserService.java` — findById, getProfile(소유권 검증), register, deactivate(소유권 검증)
- [x] `service/OrderService.java` — create, findByIdWithOwnershipCheck, findByUserId(N+1 방지), confirmByUser, cancelByUser
- [x] `service/PaymentService.java` — pay, findById, cancel, requestRefund (전 메서드 userId 소유권 검증)
- [x] `service/PaymentMethodService.java`

---

## 6단계 — 컨트롤러 (`controller/`) ✅

서비스 완성 후 REST 엔드포인트 노출.

- [x] `controller/UserController.java` — @AuthenticationPrincipal 적용 (findById, deactivate)
- [x] `controller/OrderController.java` — @AuthenticationPrincipal 적용 (findById, findByUserId, confirm, cancel)
- [x] `controller/PaymentController.java` — @AuthenticationPrincipal 적용 (전 엔드포인트)
- [x] `controller/PaymentMethodController.java`

---

## 7단계 — 보안 (`config/`, `security/`) ✅

이메일/비밀번호 로그인 + JWT 토큰 방식.

### JWT
- [x] `security/JwtTokenProvider.java` — JWT 생성/검증(void)/파싱
- [x] `security/JwtAuthenticationFilter.java` — 요청마다 토큰 검증, WARN 로깅

### 인증
- [x] `dto/request/LoginRequest.java`
- [x] `dto/response/TokenResponse.java`
- [x] `service/AuthService.java` — 로그인, 비밀번호 검증, JWT 발급, @Transactional(readOnly=true) refresh
- [x] `controller/AuthController.java`

### 설정
- [x] `config/SecurityConfig.java` — `/api/v1/auth/**`, `/api/v1/users` (POST), `/api/v1/webhooks/**` 허용

### 입력 검증
- [x] `dto/request/RegisterRequest.java` — `@Size(min = 8)` password 검증 추가

---

## 8단계 — 테스트 ✅

- [x] 단위 테스트 — Service 계층 (`@ExtendWith(MockitoExtension.class)`)
  - PaymentService: 소유권 검증 실패 케이스 포함
  - UserService: getProfile 소유권 검증, deactivate 소유권 검증 포함
  - OrderService, AuthService, PaymentMethodService
- [x] 단위 테스트 — Domain 계층 (Order, Payment, PaymentMethod, User)
- [x] Controller 테스트 (`@SpringBootTest` + `@MockitoBean` + `SecurityMockMvcConfigurers`)
  - `UserPrincipal` + `with(user(principal))` 패턴으로 실제 인증 시뮬레이션
  - 인증 없는 요청 → 401 검증
- [x] 통합 테스트 — 전체 흐름 (`@SpringBootTest`)

---

## 9단계 — PG사 연동 (`gateway/`) ✅

각 PG사별 결제 요청 / 승인 / 취소 / 웹훅 흐름 구현.

### 공통 구조
- [x] `gateway/PaymentGateway.java` — 공통 인터페이스 (charge, cancel, supports)
- [x] `gateway/PaymentGatewayResult.java` — success/failure 정적 팩토리 메서드
- [x] `gateway/PaymentGatewayFactory.java` — Provider별 Adapter 선택 (Strategy 패턴)
- [x] `gateway/GatewayConstants.java` — 공통 상수 (취소 사유, 면세 금액, 에러 코드)

### 토스페이먼츠 (TossPayments) ✅
- [x] `gateway/toss/TossPaymentsAdapter.java` — @Slf4j, DEBUG/INFO/WARN 로깅
- [x] `gateway/toss/TossPaymentsClient.java`
- [x] `gateway/toss/dto/`
- [x] `service/TossWebhookService.java` — NumberFormatException 방어, 멱등성, 로깅
- [x] 웹훅 수신 엔드포인트 (`POST /api/v1/webhooks/toss`)

### 카카오페이 (KakaoPay) ✅
- [x] `gateway/kakao/KakaoPayAdapter.java` — @Slf4j, DEBUG/INFO/WARN 로깅
- [x] `gateway/kakao/KakaoPayClient.java`
- [x] `gateway/kakao/dto/`
- [x] `service/KakaoPayWebhookService.java` — 멱등성, 로깅
- [x] 웹훅 수신 엔드포인트 (`POST /api/v1/webhooks/kakao`)

### 나이스페이 (NicePay) ✅
- [x] `gateway/nice/NicePayAdapter.java` — @Slf4j, DEBUG/INFO/WARN 로깅
- [x] `gateway/nice/NicePayClient.java`
- [x] `gateway/nice/dto/`
- [x] `service/NicePayWebhookService.java` — resultCode 검증, 멱등성, 로깅
- [x] 웹훅 수신 엔드포인트 (`POST /api/v1/webhooks/nice`)

### 네이버페이 (NaverPay) ✅
- [x] `gateway/naver/NaverPayAdapter.java` — @Slf4j, DEBUG/INFO/WARN 로깅
- [x] `gateway/naver/NaverPayClient.java`
- [x] `gateway/naver/dto/`
- [x] `service/NaverPayWebhookService.java` — 멱등성, 로깅
- [x] 웹훅 수신 엔드포인트 (`POST /api/v1/webhooks/naver`)

### 페이코 (PAYCO) ✅
- [x] `gateway/payco/PaycoAdapter.java` — @Slf4j, DEBUG/INFO/WARN 로깅
- [x] `gateway/payco/PaycoClient.java`
- [x] `gateway/payco/dto/`
- [x] `service/PaycoWebhookService.java` — 멱등성, 로깅
- [x] 웹훅 수신 엔드포인트 (`POST /api/v1/webhooks/payco`)

---

## 11단계 — 보상 패턴 적용 ✅

외부 PG API 호출과 DB 트랜잭션 분리, 오류 유형 구분.
자세한 내용: [`docs/COMPENSATION.md`](COMPENSATION.md)

- [x] `gateway/PaymentGatewayResult.java` — `transientError` 필드 추가, `transientFailure()` 팩토리 메서드
- [x] 5개 PG사 어댑터 — `catch (Exception e)` → `transientFailure()` (타임아웃/연결 불가 구분)
- [x] `exception/ErrorCode.java` — `PAYMENT_GATEWAY_TIMEOUT` (504) 추가
- [x] `service/PaymentService.pay()` — `TransactionTemplate`으로 트랜잭션 분리 (Tx1: 저장, 외부: PG API, Tx2: 결과 반영)
- [x] `service/PaymentService.cancel()` — `TransactionTemplate`으로 트랜잭션 분리 (PG 취소 후 즉시 DB 커밋)
- [x] `service/PaymentServiceTest.java` — `PlatformTransactionManager` Mock 추가, 신규 테스트 2건 (게이트웨이 에러, 일시적 오류)
- [x] `docs/COMPENSATION.md` — 보상 패턴 설계 문서 작성

---

## 10단계 — 코드 검수 및 보안 강화 ✅

전체 코드 검수 후 발견된 이슈 수정.

### 보안 (Blocker)
- [x] `PaymentService` — 전 메서드 userId 소유권 검증 추가 (`findByIdWithUser` JOIN FETCH)
- [x] `OrderController.GET /{id}` — `@AuthenticationPrincipal` 추가, `findByIdWithOwnershipCheck` 사용
- [x] `UserController.GET /{id}` — `@AuthenticationPrincipal` 추가, `getProfile` 사용
- [x] `UserController.PATCH /{id}/deactivate` — `@AuthenticationPrincipal` 추가, 소유권 검증

### 성능 (Major)
- [x] `OrderRepository` — `findByIdWithDetails`, `findByIdInWithItems` JOIN FETCH 쿼리 추가
- [x] `OrderService.findByUserId` — `findByIdInWithItems`로 교체 (N+1 방지), 2026-08-07 페이지네이션 추가
- [x] `OrderService.findByIdWithOwnershipCheck` — 신규 메서드 (User + OrderItems 한 번에 로드)
- [x] `PaymentRepository.findByIdWithUser` — PaymentMethod → User 체인 JOIN FETCH

### 안정성 (Major)
- [x] `TossWebhookService` — orderId `NumberFormatException` 방어 처리
- [x] `AuthService.refresh()` — `@Transactional(readOnly = true)` 추가

### 코드 품질 (Minor)
- [x] `JwtTokenProvider.validateToken()` — 반환 타입 `boolean` → `void` (반환값 미사용)
- [x] `RegisterRequest.password` — `@Size(min = 8)` 검증 추가
- [x] `GlobalExceptionHandler` — `@Slf4j` 추가, 미처리 예외 `ERROR` 로깅

### 로깅 정책 적용
- [x] 전 Service 계층 — `@Slf4j`, 비즈니스 이벤트 INFO / 실패 WARN 로깅
- [x] 전 Gateway Adapter — `@Slf4j`, DEBUG(진입) / INFO(성공) / WARN(실패) 로깅
- [x] 전 WebhookService — 수신 INFO / 무시 WARN / 완료 INFO 로깅
- [x] `WebhookController` — 서명 검증 실패 WARN 로깅
- [x] `JwtAuthenticationFilter` — 토큰 검증 실패 WARN 로깅
