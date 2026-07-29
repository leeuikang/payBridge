# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build & Run Commands

```bash
# Build
gradlew.bat build

# Run
gradlew.bat bootRun

# Test (Windows/Git Bash — JAVA_HOME 필수)
JAVA_HOME=/c/Users/leeuigang/.jdks/graalvm-jdk-17.0.12 ./gradlew.bat test

# Run a single test class
JAVA_HOME=... ./gradlew.bat test --tests "org.paybridge.service.PaymentServiceTest"

# Clean build
gradlew.bat clean build
```

## Tech Stack

- **Language:** Java 17
- **Framework:** Spring Boot 4.0.5
- **Build:** Gradle 9.4.1 (use `gradlew.bat` on Windows)
- **Testing:** JUnit 5 via `spring-boot-starter-test`
- **Security:** Spring Security + JWT (JJWT)
- **Persistence:** Spring Data JPA + H2 (in-memory)
- **Documentation:** SpringDoc OpenAPI (Swagger UI)

## Environment

- **JAVA_HOME** (Windows/Git Bash): `/c/Users/leeuigang/.jdks/graalvm-jdk-17.0.12`
  - Gradle 명령 실행 시 앞에 붙여야 함: `JAVA_HOME=... ./gradlew.bat test`

## Architecture

레이어드 아키텍처로 구현된 결제 게이트웨이 서비스. 패키지 구조:

```
src/main/java/org/paybridge/
├── controller/      — REST 엔드포인트 (@RestController), WebhookController 포함
├── service/         — 비즈니스 로직, 웹훅 서비스 (5개 PG사별)
├── repository/      — Spring Data JPA 레포지토리 (JOIN FETCH 쿼리 포함)
├── domain/          — JPA 엔티티 및 상수 (constant/)
├── dto/             — request / response DTO
│   ├── request/
│   └── response/
├── gateway/         — PG사 연동 Adapter + Client + DTO (5개 PG사 구현 완료)
│   ├── PaymentGateway.java          (인터페이스: charge, cancel, supports)
│   ├── PaymentGatewayResult.java    (결과 DTO: success/failure 정적 팩토리)
│   ├── PaymentGatewayFactory.java   (Spring Bean 주입으로 게이트웨이 선택)
│   ├── GatewayConstants.java        (공통 상수)
│   └── toss/ kakao/ nice/ naver/ payco/
├── security/        — JWT 필터, UserPrincipal, SecurityConfig
└── exception/       — BusinessException, ErrorCode, GlobalExceptionHandler
```

## 핵심 설계 원칙

- **의존성 방향**: Controller → Service → Repository (역방향 금지)
- **소유권 검증**: Service 레이어에서 수행 — 모든 조회/수정/삭제에 userId 비교
  - `paymentRepository.findByIdWithUser(id)` → `payment.getPaymentMethod().getUser().getId().equals(userId)`
  - `orderRepository.findByIdWithDetails(id)` → `order.getUser().getId().equals(userId)` (`findByIdWithOwnershipCheck`)
  - `userService.getProfile(requestingUserId, targetUserId)` → `requestingUserId.equals(targetUserId)`
- **N+1 방지**: 연관 엔티티가 필요한 조회는 JOIN FETCH 쿼리 사용
  - `findByIdWithUser`, `findByIdWithDetails`, `findByUserIdWithItems`, `findByIdWithPaymentMethod`
- **PG사 구분 키**: `PaymentGatewayProvider` enum (TOSS, KAKAO, NICE, NAVER, PAYCO)
- **JWT**: `JwtTokenProvider.validateToken()`은 `void` 반환 (성공 시 정상, 실패 시 예외 throw)
- **입력 검증**: `RegisterRequest.password`는 `@Size(min = 8)` 포함

## 로깅 정책

| 레이어 | 레벨 | 내용 |
|--------|------|------|
| Service | INFO | 비즈니스 이벤트 (생성, 완료, 취소) |
| Service | WARN | 예상 가능한 실패, 무시된 웹훅 |
| Gateway Adapter | DEBUG | 메서드 진입 (paymentKey, amount) |
| Gateway Adapter | INFO | API 호출 성공 (transactionId) |
| Gateway Adapter | WARN | API 호출 실패 |
| WebhookController | WARN | 서명 검증 실패 |
| JwtAuthenticationFilter | WARN | 토큰 검증 실패 |
| GlobalExceptionHandler | ERROR | 미처리 예외 (stacktrace 포함) |

민감 정보(비밀번호, 카드번호, JWT 토큰 값)는 절대 로그에 포함하지 않습니다.

## 테스트 패턴

- **Service 단위 테스트**: `@ExtendWith(MockitoExtension.class)` + `@Mock` + `@InjectMocks`
- **Controller 테스트**: `@SpringBootTest(MOCK)` + `@MockitoBean` + `SecurityMockMvcConfigurers`
- **인증 시뮬레이션**: `with(user(UserPrincipal))` — `@WithMockUser` 사용 금지 (getId() 필요)
- **Entity ID 설정**: `ReflectionTestUtils.setField(entity, "id", value)`
- **`@MockBean` 사용 금지**: Spring Boot 4.x에서는 `@MockitoBean` 사용

---

## Documentation

프로젝트 문서는 `docs/` 디렉토리에 있습니다. 코드 작성 전 반드시 참고하세요.

| 문서 | 설명 |
|------|------|
| [`docs/CONVENTIONS.md`](docs/CONVENTIONS.md) | 네이밍 규칙, 코드 스타일, 로깅 정책, Git 커밋 메시지 형식 |
| [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) | 레이어드 아키텍처, 패키지 구조, 소유권 검증, N+1 방지, API 목록 |
| [`docs/SERVICE_POLICY.md`](docs/SERVICE_POLICY.md) | 인증/주문/결제/결제수단/웹훅 비즈니스 규칙 및 상태 흐름 |
| [`docs/COMPENSATION.md`](docs/COMPENSATION.md) | 결제 실패 보상 패턴, 트랜잭션 분리 설계, 오류 유형 구분 |
| [`docs/CODE_REVIEW.md`](docs/CODE_REVIEW.md) | 리뷰어/작성자 체크리스트, PR 규칙, 댓글 에티켓, 승인 기준 |
| [`docs/TESTING.md`](docs/TESTING.md) | 테스트 종류, 작성 규칙, Controller 테스트 보안 설정, 실행 명령어 |
| [`docs/DESIGN_PATTERNS.md`](docs/DESIGN_PATTERNS.md) | Adapter/Strategy/Webhook 패턴 실제 코드 예제, 안티패턴 정리 |
| [`docs/DATABASE.md`](docs/DATABASE.md) | 테이블 정의, DDL, JOIN FETCH 쿼리 목록, 인덱스 전략 |
| [`docs/TODO.md`](docs/TODO.md) | 전체 작업 순서 및 완료 현황 |

### 주요 지침 요약

- **컨벤션**: 생성자 주입 사용, 와일드카드 임포트 금지, 상수는 `GatewayConstants`에 집중
- **보안**: 모든 리소스 접근에 소유권 검증, `@AuthenticationPrincipal`로 userId 추출
- **테스트**: AAA 패턴, `@MockitoBean`, `with(user(principal))`, `ReflectionTestUtils.setField`
- **디자인 패턴**: PG사 연동은 Adapter, PG사 선택은 Strategy(`PaymentGatewayFactory`), 복잡한 객체 생성은 Builder
