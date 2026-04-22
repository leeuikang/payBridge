# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build & Run Commands

```bash
# Build
gradlew.bat build

# Run
gradlew.bat bootRun

# Test
gradlew.bat test

# Run a single test class
gradlew.bat test --tests "org.paybridge.SomeTestClass"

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

## Environment

- **JAVA_HOME** (Windows/Git Bash): `/c/Users/leeuigang/.jdks/graalvm-jdk-17.0.12`
  - Gradle 명령 실행 시 앞에 붙여야 함: `JAVA_HOME=... ./gradlew.bat test`

## Architecture

레이어드 아키텍처로 구현된 결제 게이트웨이 서비스. 패키지 구조:

```
src/main/java/org/paybridge/
├── controller/      — REST 엔드포인트 (@RestController)
├── service/         — 비즈니스 로직
├── repository/      — Spring Data JPA 레포지토리
├── domain/          — JPA 엔티티 및 상수 (constant/)
├── dto/             — request / response DTO
│   ├── request/
│   └── response/
├── gateway/         — PG사 연동 Adapter 인터페이스 및 구현체
│   ├── PaymentGateway.java          (인터페이스)
│   ├── PaymentGatewayResult.java    (결과 DTO)
│   └── PaymentGatewayFactory.java   (Spring Bean 주입으로 게이트웨이 선택)
├── security/        — JWT 필터, UserPrincipal, SecurityConfig
└── exception/       — BusinessException, ErrorCode, GlobalExceptionHandler
```

주요 설계 원칙:
- Controller → Service → Repository 의존성 방향 준수
- 소유권 검증(ownership check)은 Service 레이어에서 수행
- N+1 방지: 소유자 확인이 필요한 조회는 `JOIN FETCH` 쿼리(`findByIdWithUser`) 사용
- PG사 구분 키: `PaymentGatewayProvider` enum (TOSS, KAKAO, NICE, NAVER, PAYCO)

Configuration lives in `src/main/resources/application.properties`. The application name is `payBridge`.

---

## Documentation

프로젝트 문서는 `docs/` 디렉토리에 있습니다. 코드 작성 전 반드시 참고하세요.

| 문서 | 설명 |
|------|------|
| [`docs/CONVENTIONS.md`](docs/CONVENTIONS.md) | 네이밍 규칙, 코드 스타일, 파일 구조, Git 커밋 메시지 형식 |
| [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) | 레이어드 아키텍처, 패키지 구조, REST API 설계 원칙, 데이터 흐름 |
| [`docs/CODE_REVIEW.md`](docs/CODE_REVIEW.md) | 리뷰어/작성자 체크리스트, PR 규칙, 댓글 에티켓, 승인 기준 |
| [`docs/TESTING.md`](docs/TESTING.md) | 테스트 종류, 작성 규칙, Mock 사용법, 커버리지 목표, 실행 명령어 |
| [`docs/DESIGN_PATTERNS.md`](docs/DESIGN_PATTERNS.md) | 권장 디자인 패턴 예제 및 안티패턴 정리 |
| [`docs/DATABASE.md`](docs/DATABASE.md) | 테이블 정의, DDL, 컬럼 설명, 인덱스 전략 |

### 주요 지침 요약

- **컨벤션**: 생성자 주입 사용, 와일드카드 임포트 금지, 상수는 `UPPER_SNAKE_CASE`
- **아키텍처**: Controller → Service → Repository 의존성 방향 준수
- **테스트**: AAA(Arrange-Act-Assert) 패턴, 단위/통합/슬라이스 테스트 구분
- **디자인 패턴**: 복잡한 객체 생성엔 Builder, 외부 API엔 Adapter, 다형적 처리엔 Strategy
