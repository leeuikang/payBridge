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
├── PayBridgeApplication.java
├── controller/
│   ├── PaymentController.java
│   └── UserController.java
├── service/
│   ├── PaymentService.java
│   └── UserService.java
├── repository/
│   ├── PaymentRepository.java
│   └── UserRepository.java
├── domain/
│   ├── Payment.java
│   ├── User.java
│   └── enums/
│       └── PaymentStatus.java
├── dto/
│   ├── request/
│   │   └── PaymentRequest.java
│   └── response/
│       └── PaymentResponse.java
├── config/
│   ├── SecurityConfig.java
│   └── JpaConfig.java
└── exception/
    ├── GlobalExceptionHandler.java
    ├── PaymentException.java
    └── ErrorResponse.java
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
