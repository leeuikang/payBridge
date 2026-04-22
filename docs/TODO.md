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
- [x] `application-local.properties` — H2 인메모리 DB (MODE=MySQL)
- [x] `config/JpaConfig.java` — JPA Auditing 설정

---

## 3단계 — 레포지토리 (`repository/`) ✅

엔티티 기반으로 작성.

- [x] `repository/UserRepository.java`
- [x] `repository/OrderRepository.java`
- [x] `repository/PaymentRepository.java`
- [x] `repository/PaymentMethodRepository.java`

---

## 4단계 — 예외 처리 (`exception/`) ✅

서비스 작성 전에 예외 구조 확립.

- [x] `exception/ErrorCode.java` — 에러 코드 enum (HTTP 상태 + 메시지)
- [x] `exception/BusinessException.java` — 커스텀 예외 (ErrorCode 기반, 필요 시 하위 예외 추가)
- [x] `exception/ErrorDetail.java` — 에러 상세 DTO
- [x] `exception/ErrorResponse.java` — 에러 응답 DTO
- [x] `exception/GlobalExceptionHandler.java` — `@RestControllerAdvice`

---

## 5단계 — 서비스 (`service/`) ✅

핵심 비즈니스 로직 구현.

- [x] `service/UserService.java`
- [x] `service/OrderService.java`
- [x] `service/PaymentService.java`
- [x] `service/PaymentMethodService.java`

---

## 6단계 — 컨트롤러 (`controller/`) ✅

서비스 완성 후 REST 엔드포인트 노출.

- [x] `controller/UserController.java`
- [x] `controller/OrderController.java`
- [x] `controller/PaymentController.java`
- [x] `controller/PaymentMethodController.java`

---

## 7단계 — 보안 (`config/`, `security/`) ✅

이메일/비밀번호 로그인 + JWT 토큰 방식. 기본 기능 완성 후 적용.

### 사전 작업 (엔티티/스키마 수정)
- [x] `domain/User.java` — `password` 필드 추가
- [x] `resources/schema.sql` — `users` 테이블에 `password` 컬럼 추가
- [x] `DATABASE.md` — users 테이블 정의 업데이트

### 의존성
- [x] `build.gradle` — `spring-boot-starter-security`, `jjwt` 추가

### JWT
- [x] `security/JwtTokenProvider.java` — JWT 생성/검증/파싱
- [x] `security/JwtAuthenticationFilter.java` — 요청마다 토큰 검증 (`OncePerRequestFilter`)

### 인증
- [x] `dto/request/LoginRequest.java` — email, password
- [x] `dto/response/TokenResponse.java` — accessToken, refreshToken
- [x] `service/AuthService.java` — 로그인 처리, 비밀번호 검증, JWT 발급
- [x] `controller/AuthController.java` — `POST /api/v1/auth/login`, `POST /api/v1/auth/refresh`

### 설정
- [x] `config/SecurityConfig.java` — 필터 체인, URL 권한 설정 (`/api/v1/auth/**` 허용, 나머지 인증 필요)

### 기존 코드 수정 (검토 이슈 반영)
- [x] `dto/request/OrderRequest.java` — `userId` 필드 제거, `@AuthenticationPrincipal`로 대체

---

## 8단계 — 테스트

각 단계 완료 시 병행 작성 권장.

- [x] 단위 테스트 — Service 계층 (`@ExtendWith(MockitoExtension.class)`)
- [x] 단위 테스트 — Domain 계층 (Order, Payment, PaymentMethod, User)
- [x] 슬라이스 테스트 — Controller 계층 (`@WebMvcTest`)
- [x] 통합 테스트 — 전체 흐름 (`@SpringBootTest`)

---

## 9단계 — PG사 연동 (`gateway/`)

각 PG사별 결제 요청 / 승인 / 취소 / 웹훅 흐름 구현.
공통 인터페이스(`PaymentGateway`)를 정의하고 각 PG사는 Adapter 패턴으로 구현.

### 공통 구조
- [x] `gateway/PaymentGateway.java` — 공통 인터페이스 (charge, cancel, supports)
- [x] `gateway/PaymentGatewayResult.java` — 공통 결과 DTO
- [x] `gateway/PaymentGatewayFactory.java` — PaymentGatewayProvider별 Adapter 선택

### 토스페이먼츠 (TossPayments)
- [x] `gateway/toss/TossPaymentsAdapter.java` — PaymentGateway 구현체
- [x] `gateway/toss/TossPaymentsClient.java` — REST API 호출
- [x] `gateway/toss/dto/` — 요청/응답 DTO
- [x] 웹훅 수신 엔드포인트 (`POST /api/v1/webhooks/toss`)

### 카카오페이 (KakaoPay)
- [ ] `gateway/kakao/KakaoPayAdapter.java`
- [ ] `gateway/kakao/KakaoPayClient.java`
- [ ] `gateway/kakao/dto/`
- [ ] 웹훅 수신 엔드포인트 (`POST /api/v1/webhooks/kakao`)

### 나이스페이 (NicePay)
- [ ] `gateway/nice/NicePayAdapter.java`
- [ ] `gateway/nice/NicePayClient.java`
- [ ] `gateway/nice/dto/`
- [ ] 웹훅 수신 엔드포인트 (`POST /api/v1/webhooks/nice`)

### 네이버페이 (NaverPay)
- [ ] `gateway/naver/NaverPayAdapter.java`
- [ ] `gateway/naver/NaverPayClient.java`
- [ ] `gateway/naver/dto/`
- [ ] 웹훅 수신 엔드포인트 (`POST /api/v1/webhooks/naver`)

### 페이코 (PAYCO)
- [ ] `gateway/payco/PaycoAdapter.java`
- [ ] `gateway/payco/PaycoClient.java`
- [ ] `gateway/payco/dto/`
- [ ] 웹훅 수신 엔드포인트 (`POST /api/v1/webhooks/payco`)
