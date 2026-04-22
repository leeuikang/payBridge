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
- 비즈니스 로직 포함 금지

### Application Layer (`service/`)
- 유스케이스 구현
- 트랜잭션 경계 정의 (`@Transactional`)
- 여러 Repository/외부 서비스 조합
- 도메인 규칙 조율

### Domain Layer (`domain/`)
- 엔티티(Entity) 및 값 객체(Value Object)
- 도메인 규칙 및 불변식(invariant) 포함
- 외부 의존성 없음 (순수 Java)

### Infrastructure Layer (`repository/`, `config/`, 외부 연동)
- 데이터베이스 접근 (Spring Data JPA)
- 외부 API 연동 (결제 게이트웨이 등)
- 설정 및 인프라 빈 정의

---

## 패키지 구조

```
org.paybridge
├── PayBridgeApplication.java                  # 애플리케이션 진입점
├── controller/
│   ├── AuthController.java                    # 로그인, 토큰 갱신 엔드포인트
│   ├── OrderController.java                   # 주문 생성·조회·확인·취소 엔드포인트
│   ├── PaymentController.java                 # 결제 처리·취소·환불 엔드포인트
│   ├── PaymentMethodController.java           # 결제수단 등록·조회·삭제 엔드포인트
│   └── UserController.java                    # 회원가입·조회·비활성화 엔드포인트
├── service/
│   ├── AuthService.java                       # 로그인 인증, JWT 발급·갱신
│   ├── OrderService.java                      # 주문 생성·상태 변경 비즈니스 로직
│   ├── PaymentMethodService.java              # 결제수단 등록·기본 설정 비즈니스 로직
│   ├── PaymentService.java                    # 결제 처리·환불 비즈니스 로직
│   └── UserService.java                       # 회원 조회·가입·비활성화 비즈니스 로직
├── repository/
│   ├── OrderRepository.java                   # 주문 DB 접근 (JPA)
│   ├── PaymentMethodRepository.java           # 결제수단 DB 접근 (JPA)
│   ├── PaymentRepository.java                 # 결제 DB 접근 (JPA)
│   └── UserRepository.java                    # 회원 DB 접근 (JPA)
├── domain/
│   ├── Order.java                             # 주문 엔티티 (confirm·cancel·ship 도메인 메서드 포함)
│   ├── OrderItem.java                         # 주문 항목 엔티티
│   ├── Payment.java                           # 결제 엔티티 (complete·fail·cancel·refund 도메인 메서드 포함)
│   ├── PaymentMethod.java                     # 결제수단 엔티티 (markAsDefault 도메인 메서드 포함)
│   ├── User.java                              # 회원 엔티티 (deactivate 도메인 메서드 포함)
│   └── constant/
│       ├── OrderStatus.java                   # 주문 상태 enum (PENDING→DELIVERED)
│       ├── PaymentGatewayProvider.java        # PG사 구분 enum (TOSS·KAKAO·NICE·NAVER·PAYCO)
│       ├── PaymentMethodType.java             # 결제수단 유형 enum (CARD·BANK_TRANSFER 등)
│       └── PaymentStatus.java                 # 결제 상태 enum (PENDING→REFUNDED 등)
├── dto/
│   ├── request/
│   │   ├── LoginRequest.java                  # 로그인 요청 (email, password)
│   │   ├── OrderItemRequest.java              # 주문 항목 요청 (productId, quantity, unitPrice)
│   │   ├── OrderRequest.java                  # 주문 생성 요청 (items, shippingAddress)
│   │   ├── PaymentMethodRequest.java          # 결제수단 등록 요청 (type, cardNumber 등)
│   │   ├── PaymentRequest.java                # 결제 요청 (orderId, paymentMethodId, amount)
│   │   ├── RefreshTokenRequest.java           # 토큰 갱신 요청 (refreshToken)
│   │   └── RegisterRequest.java              # 회원가입 요청 (email, name, password)
│   └── response/
│       ├── ApiResponse.java                   # 공통 응답 래퍼 (success, data, error, timestamp)
│       ├── OrderItemResponse.java             # 주문 항목 응답
│       ├── OrderResponse.java                 # 주문 응답
│       ├── PaymentMethodResponse.java         # 결제수단 응답
│       ├── PaymentResponse.java               # 결제 응답
│       ├── TokenResponse.java                 # JWT 토큰 응답 (accessToken, refreshToken)
│       └── UserResponse.java                  # 회원 응답
├── security/
│   ├── CustomUserDetailsService.java          # Spring Security용 사용자 로드 (이메일·ID)
│   ├── JwtAuthenticationFilter.java           # 요청마다 JWT 검증 후 SecurityContext 설정
│   ├── JwtTokenProvider.java                  # JWT 생성·검증·파싱
│   └── UserPrincipal.java                     # 인증된 사용자 정보 래퍼 (UserDetails 구현)
├── config/
│   ├── JpaConfig.java                         # JPA Auditing 활성화
│   ├── SecurityConfig.java                    # Security 필터 체인·URL 권한 설정
│   └── SwaggerConfig.java                     # Swagger/OpenAPI 문서 설정
├── gateway/
│   ├── PaymentGateway.java                    # PG사 공통 인터페이스 (charge, cancel, supports)
│   ├── PaymentGatewayFactory.java             # PaymentGatewayProvider별 Adapter 선택
│   ├── PaymentGatewayResult.java             # PG사 응답 공통 DTO (success, gatewayTransactionId 등)
│   ├── toss/                                  # 토스페이먼츠 Adapter (예정)
│   ├── kakao/                                 # 카카오페이 Adapter (예정)
│   ├── nice/                                  # 나이스페이 Adapter (예정)
│   ├── naver/                                 # 네이버페이 Adapter (예정)
│   └── payco/                                 # 페이코 Adapter (예정)
└── exception/
    ├── BusinessException.java                 # 비즈니스 예외 기반 클래스 (ErrorCode 포함)
    ├── ErrorCode.java                         # 에러 코드 enum (HTTP 상태 + 메시지 매핑)
    ├── ErrorDetail.java                       # 에러 상세 DTO (code, message)
    ├── ErrorResponse.java                     # 에러 응답 DTO (success=false, error, timestamp)
    └── GlobalExceptionHandler.java            # 전역 예외 처리 (@RestControllerAdvice)
```

---

## API 설계 원칙

### REST API 규칙
- URL은 복수 명사 사용: `/api/v1/payments`
- HTTP 메서드로 행위 표현
- 버전 관리: `/api/v1/`

| 메서드 | 경로 | 설명 |
|--------|------|------|
| GET | `/api/v1/payments` | 목록 조회 |
| GET | `/api/v1/payments/{id}` | 단건 조회 |
| POST | `/api/v1/payments` | 생성 |
| PUT | `/api/v1/payments/{id}` | 전체 수정 |
| PATCH | `/api/v1/payments/{id}` | 부분 수정 |
| DELETE | `/api/v1/payments/{id}` | 삭제 |

### 응답 형식
```json
{
  "success": true,
  "data": { ... },
  "error": null,
  "timestamp": "2026-04-20T12:00:00Z"
}
```

---

## 데이터 흐름

```
Client
  │
  ▼
Controller (DTO 변환, 유효성 검증)
  │
  ▼
Service (비즈니스 로직, 트랜잭션)
  │
  ├──► Repository (DB 접근)
  │
  └──► External API (결제 게이트웨이 등)
```

---

## 의존성 방향

- Controller → Service → Repository
- 상위 계층이 하위 계층에 의존 (역방향 금지)
- Domain 계층은 어느 계층에도 의존하지 않음

---

## 환경별 설정

| 환경 | 프로파일 | 설명 |
|------|----------|------|
| 로컬 개발 | `local` | H2 인메모리 DB |
| 개발 서버 | `dev` | 개발용 DB |
| 운영 서버 | `prod` | 운영 DB, 외부 연동 활성화 |

```bash
# 프로파일 지정 실행
gradlew.bat bootRun --args='--spring.profiles.active=dev'
```
