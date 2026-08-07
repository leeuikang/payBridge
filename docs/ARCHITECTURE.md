# 아키텍처 가이드

## 개요

payBridge는 Spring Boot 기반의 결제 처리 백엔드 서비스입니다.
레이어드 아키텍처(Layered Architecture)를 기반으로 하며, 각 계층은 명확한 책임을 가집니다.

---

## 계층 구조

```
┌─────────────────────────────┐
│       Presentation Layer     │  Controller (HTTP 요청/응답)
├─────────────────────────────┤
│       Application Layer      │  Service (유스케이스, 트랜잭션)
├─────────────────────────────┤
│         Domain Layer         │  Entity, Domain Logic
├─────────────────────────────┤
│      Infrastructure Layer    │  Repository, External API, DB
└─────────────────────────────┘
```

### Presentation Layer (`controller/`)
- HTTP 요청을 받아 Service로 위임
- 입력 유효성 검증 (`@Valid`)
- DTO로 요청/응답 변환
- `@AuthenticationPrincipal UserPrincipal`로 인증된 사용자 ID 추출
- 비즈니스 로직 포함 금지

### Application Layer (`service/`)
- 유스케이스 구현
- 트랜잭션 경계 정의 (`@Transactional`)
- 소유권 검증(ownership check) 수행 — 타인 리소스 접근 차단
- 여러 Repository/외부 서비스 조합
- 도메인 규칙 조율

### Domain Layer (`domain/`)
- 엔티티(Entity) 및 값 객체(Value Object)
- 도메인 규칙 및 불변식(invariant) 포함 (confirm/cancel/deactivate 등 상태 전이 메서드)
- 외부 의존성 없음 (순수 Java)

### Infrastructure Layer (`repository/`, `config/`, 외부 연동)
- 데이터베이스 접근 (Spring Data JPA)
- 외부 API 연동 (결제 게이트웨이 등)
- 설정 및 인프라 빈 정의

---

## 패키지 구조

```
org.paybridge
├── PayBridgeApplication.java
├── controller/
│   ├── AuthController.java                    # 로그인, 토큰 갱신
│   ├── OrderController.java                   # 주문 생성·조회·확인·취소
│   ├── PaymentController.java                 # 결제 처리·취소·환불
│   ├── PaymentMethodController.java           # 결제수단 등록·조회·삭제
│   ├── UserController.java                    # 회원가입·조회·비활성화
│   └── WebhookController.java                 # PG사 웹훅 수신 (5개 PG사)
├── service/
│   ├── AuthService.java                       # 로그인 인증, JWT 발급·갱신
│   ├── KakaoPayWebhookService.java            # 카카오페이 웹훅 처리
│   ├── NaverPayWebhookService.java            # 네이버페이 웹훅 처리
│   ├── NicePayWebhookService.java             # 나이스페이 웹훅 처리
│   ├── OrderService.java                      # 주문 생성·상태 변경
│   ├── PaycoWebhookService.java               # 페이코 웹훅 처리
│   ├── PaymentMethodService.java              # 결제수단 등록·기본 설정
│   ├── PaymentService.java                    # 결제 처리·환불
│   ├── TossWebhookService.java                # 토스페이먼츠 웹훅 처리
│   └── UserService.java                       # 회원 조회·가입·비활성화
├── repository/
│   ├── OrderRepository.java                   # 주문 DB 접근 (JOIN FETCH 쿼리 포함)
│   ├── PaymentMethodRepository.java           # 결제수단 DB 접근
│   ├── PaymentRepository.java                 # 결제 DB 접근 (JOIN FETCH 쿼리 포함)
│   └── UserRepository.java                    # 회원 DB 접근
├── domain/
│   ├── Order.java                             # 주문 엔티티 (confirm·cancel·ship)
│   ├── OrderItem.java                         # 주문 항목 엔티티
│   ├── Payment.java                           # 결제 엔티티 (complete·fail·cancel·refund)
│   ├── PaymentMethod.java                     # 결제수단 엔티티 (markAsDefault)
│   ├── User.java                              # 회원 엔티티 (deactivate)
│   └── constant/
│       ├── OrderStatus.java                   # PENDING·CONFIRMED·SHIPPED·DELIVERED·CANCELLED
│       ├── PaymentGatewayProvider.java        # TOSS·KAKAO·NICE·NAVER·PAYCO
│       ├── PaymentMethodType.java             # CARD·BANK_TRANSFER·VIRTUAL_ACCOUNT 등
│       └── PaymentStatus.java                 # PENDING·COMPLETED·FAILED·CANCELLED·REFUND_REQUESTED·REFUNDED
├── dto/
│   ├── request/
│   │   ├── LoginRequest.java
│   │   ├── OrderItemRequest.java
│   │   ├── OrderRequest.java
│   │   ├── PaymentMethodRequest.java
│   │   ├── PaymentRequest.java
│   │   ├── RefreshTokenRequest.java
│   │   └── RegisterRequest.java              # @Size(min=8) password 검증 포함
│   └── response/
│       ├── ApiResponse.java                   # 공통 응답 래퍼 (success, data, error, timestamp)
│       ├── OrderItemResponse.java
│       ├── OrderResponse.java
│       ├── PaymentMethodResponse.java
│       ├── PaymentResponse.java
│       ├── TokenResponse.java
│       └── UserResponse.java
├── security/
│   ├── CustomUserDetailsService.java          # Spring Security용 사용자 로드
│   ├── JwtAuthenticationFilter.java           # 요청마다 JWT 검증 후 SecurityContext 설정
│   ├── JwtTokenProvider.java                  # JWT 생성·검증(void)·파싱
│   └── UserPrincipal.java                     # 인증된 사용자 정보 래퍼 (UserDetails 구현)
├── config/
│   ├── JpaConfig.java
│   ├── SecurityConfig.java
│   └── SwaggerConfig.java
├── gateway/
│   ├── PaymentGateway.java                    # charge / cancel / supports 공통 인터페이스
│   ├── PaymentGatewayFactory.java             # Provider별 Adapter 선택
│   ├── PaymentGatewayResult.java
│   ├── GatewayConstants.java                  # 공통 상수 (취소 사유, 면세 금액, connect/read timeout 등)
│   ├── GatewayHttpClientFactory.java          # 5개 Client 공통 RestClient 요청 팩토리 (connect/read timeout 적용)
│   ├── toss/
│   │   ├── TossPaymentsAdapter.java
│   │   ├── TossPaymentsClient.java
│   │   └── dto/
│   ├── kakao/
│   │   ├── KakaoPayAdapter.java
│   │   ├── KakaoPayClient.java
│   │   └── dto/
│   ├── nice/
│   │   ├── NicePayAdapter.java
│   │   ├── NicePayClient.java
│   │   └── dto/
│   ├── naver/
│   │   ├── NaverPayAdapter.java
│   │   ├── NaverPayClient.java
│   │   └── dto/
│   └── payco/
│       ├── PaycoAdapter.java
│       ├── PaycoClient.java
│       └── dto/
└── exception/
    ├── BusinessException.java
    ├── ErrorCode.java
    ├── ErrorDetail.java
    ├── ErrorResponse.java
    └── GlobalExceptionHandler.java            # @Slf4j 포함, unhandled 예외 ERROR 로깅
```

---

## API 설계 원칙

### REST API 규칙
- URL은 복수 명사 사용: `/api/v1/payments`
- HTTP 메서드로 행위 표현
- 버전 관리: `/api/v1/`

| 메서드 | 경로 | 설명 | 인증 |
|--------|------|------|------|
| POST | `/api/v1/auth/login` | 로그인 | 불필요 |
| POST | `/api/v1/auth/refresh` | 토큰 갱신 | 불필요 |
| POST | `/api/v1/users` | 회원가입 | 불필요 |
| GET | `/api/v1/users/{id}` | 본인 프로필 조회 | 필요 (본인만) |
| PATCH | `/api/v1/users/{id}/deactivate` | 본인 계정 비활성화 | 필요 (본인만) |
| POST | `/api/v1/orders` | 주문 생성 | 필요 |
| GET | `/api/v1/orders` | 내 주문 목록 | 필요 |
| GET | `/api/v1/orders/{id}` | 주문 단건 조회 | 필요 (본인만) |
| PATCH | `/api/v1/orders/{id}/confirm` | 주문 확인 | 필요 (본인만) |
| PATCH | `/api/v1/orders/{id}/cancel` | 주문 취소 | 필요 (본인만) |
| POST | `/api/v1/payments` | 결제 처리 | 필요 |
| GET | `/api/v1/payments/{id}` | 결제 단건 조회 | 필요 (본인만) |
| PATCH | `/api/v1/payments/{id}/cancel` | 결제 취소 | 필요 (본인만) |
| PATCH | `/api/v1/payments/{id}/refund` | 환불 요청 | 필요 (본인만) |
| POST | `/api/v1/payment-methods` | 결제수단 등록 | 필요 |
| GET | `/api/v1/payment-methods` | 내 결제수단 목록 | 필요 |
| DELETE | `/api/v1/payment-methods/{id}` | 결제수단 삭제 | 필요 (본인만) |
| PATCH | `/api/v1/payment-methods/{id}/default` | 기본 결제수단 설정 | 필요 (본인만) |
| POST | `/api/v1/webhooks/toss` | 토스 웹훅 수신 | HMAC 서명 검증 |
| POST | `/api/v1/webhooks/kakao` | 카카오 웹훅 수신 | HMAC 서명 검증 |
| POST | `/api/v1/webhooks/nice` | 나이스 웹훅 수신 | HMAC 서명 검증 |
| POST | `/api/v1/webhooks/naver` | 네이버 웹훅 수신 | HMAC 서명 검증 |
| POST | `/api/v1/webhooks/payco` | 페이코 웹훅 수신 | HMAC 서명 검증 |

### 응답 형식
```json
{
  "success": true,
  "data": { ... },
  "error": null,
  "timestamp": "2026-04-20T12:00:00"
}
```

---

## 소유권 검증 (Ownership Check)

모든 리소스 접근은 Service 레이어에서 소유권을 검증합니다.

```java
// PaymentService — findByIdWithUser JOIN FETCH로 User까지 한 번에 로드
private Payment findByIdAndVerifyOwnership(Long userId, Long paymentId) {
    Payment payment = paymentRepository.findByIdWithUser(paymentId)
            .orElseThrow(() -> new BusinessException(ErrorCode.PAYMENT_NOT_FOUND));
    if (!payment.getPaymentMethod().getUser().getId().equals(userId))
        throw new BusinessException(ErrorCode.ACCESS_DENIED);
    return payment;
}

// OrderService
public Order findByIdWithOwnershipCheck(Long userId, Long orderId) {
    Order order = orderRepository.findByIdWithDetails(orderId)
            .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
    if (!order.getUser().getId().equals(userId))
        throw new BusinessException(ErrorCode.ACCESS_DENIED);
    return order;
}

// UserService
public User getProfile(Long requestingUserId, Long targetUserId) {
    if (!requestingUserId.equals(targetUserId))
        throw new BusinessException(ErrorCode.ACCESS_DENIED);
    return findById(targetUserId);
}
```

Controller에서는 `@AuthenticationPrincipal UserPrincipal principal`로 userId를 추출해 Service에 전달합니다.

---

## N+1 방지 전략

컬렉션 또는 연관 엔티티 접근이 필요한 쿼리는 반드시 `JOIN FETCH`를 사용합니다.

| Repository 메서드 | 용도 |
|-------------------|------|
| `OrderRepository.findByIdWithUser` | 소유권 확인 (User만 필요) |
| `OrderRepository.findByIdWithDetails` | 단건 조회 응답 (User + OrderItems) |
| `OrderRepository.findByUserId(Pageable)` | 목록 페이지 조회 (ID만, 컬렉션 fetch join 없음 — 페이징과 충돌 방지) |
| `OrderRepository.findByIdInWithItems` | 위에서 확정된 페이지의 ID로 User + OrderItems 재조회 (N+1 방지, DISTINCT 포함) |
| `PaymentRepository.findByIdWithUser` | 결제 소유권 확인 (PaymentMethod → User) |

---

## 데이터 흐름

```
Client
  │
  ▼
JwtAuthenticationFilter (토큰 검증 → SecurityContext 설정)
  │
  ▼
Controller (DTO 변환, @Valid 검증, @AuthenticationPrincipal로 userId 추출)
  │
  ▼
Service (소유권 검증, 비즈니스 로직, 트랜잭션)
  │
  ├──► Repository (DB 접근, JOIN FETCH)
  │
  └──► Gateway Adapter (PG사 API 호출)
            │
            └──► PG사 Client (HTTP RestClient 호출)
```

---

## 의존성 방향

- Controller → Service → Repository
- 상위 계층이 하위 계층에 의존 (역방향 금지)
- Domain 계층은 어느 계층에도 의존하지 않음
- Gateway Adapter는 Service가 호출, Client는 Adapter만 호출

---

## 환경별 설정

| 환경 | 프로파일 | 설명 |
|------|----------|------|
| 로컬 개발 | (기본) | H2 인메모리 DB, `application.properties` |
| 개발 서버 | `dev` | 개발용 DB |
| 운영 서버 | `prod` | 운영 DB, 외부 연동 활성화 |

```bash
# 프로파일 지정 실행
gradlew.bat bootRun --args='--spring.profiles.active=dev'
```
