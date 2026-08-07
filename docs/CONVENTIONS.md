# 코딩 컨벤션

## 네이밍 규칙

### 클래스
- **PascalCase** 사용
- 역할이 명확히 드러나는 이름 사용
- 예: `PaymentService`, `OrderRepository`, `UserController`

### 메서드 / 변수
- **camelCase** 사용
- 동사로 시작하는 메서드명
- 예: `findById()`, `findByIdWithOwnershipCheck()`, `isActive`

### 상수
- **UPPER_SNAKE_CASE** 사용
- 상수는 `GatewayConstants` 등 전용 상수 클래스에 모아서 관리
- 예: `DEFAULT_CANCEL_REASON`, `GATEWAY_UNAVAILABLE`, `DEFAULT_TAX_FREE_AMOUNT`

### 패키지
- **소문자** 사용, 단어 구분 없이 연속으로 작성
- 예: `org.paybridge.gateway`, `org.paybridge.security`

---

## 파일 구조

```
src/
├── main/
│   ├── java/org/paybridge/
│   │   ├── controller/     # REST API 엔드포인트
│   │   ├── service/        # 비즈니스 로직 (웹훅 서비스 포함)
│   │   ├── repository/     # 데이터 접근 계층
│   │   ├── domain/         # 엔티티 및 도메인 모델
│   │   │   └── constant/   # enum 상수 (OrderStatus, PaymentStatus 등)
│   │   ├── dto/            # 요청/응답 DTO
│   │   │   ├── request/
│   │   │   └── response/
│   │   ├── gateway/        # PG사 Adapter + Client + DTO
│   │   │   ├── toss/
│   │   │   ├── kakao/
│   │   │   ├── nice/
│   │   │   ├── naver/
│   │   │   └── payco/
│   │   ├── security/       # JWT 필터, UserPrincipal, SecurityConfig
│   │   ├── config/         # 설정 클래스 (JPA, Security, Swagger)
│   │   └── exception/      # BusinessException, ErrorCode, GlobalExceptionHandler
│   └── resources/
│       ├── application.properties
│       └── schema.sql
└── test/
    └── java/org/paybridge/
        ├── controller/     # @SpringBootTest + @MockitoBean 슬라이스 테스트
        ├── service/        # @ExtendWith(MockitoExtension.class) 단위 테스트
        └── domain/         # 도메인 로직 단위 테스트
```

---

## 코드 스타일

### 들여쓰기 및 포맷
- 들여쓰기: 스페이스 4칸
- 줄 길이: 최대 120자
- 중괄호: K&R 스타일 (같은 줄에 여는 중괄호)

```java
public class PaymentService {
    public void processPayment(PaymentRequest request) {
        if (request.isValid()) {
            // 처리 로직
        }
    }
}
```

### 임포트
- 와일드카드 임포트 금지 (`import java.util.*` 사용 불가)
- 사용하지 않는 임포트 제거
- 정렬 순서: Java 표준 라이브러리 → 서드파티 → 프로젝트 내부

### 주석
- 자명한 코드에는 주석 불필요
- 비자명한 제약, 미묘한 불변식, 특정 버그 우회 목적에만 주석 작성
- TODO 주석 형식: `// TODO(작성자): 설명`

---

## Spring Boot 관련 컨벤션

### 어노테이션 순서
```java
@Slf4j
@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
public class PaymentController { ... }
```

### 생성자 주입 방식 사용 (필드 주입 금지)
```java
// 올바른 예 (Lombok 활용)
@RequiredArgsConstructor
public class PaymentService {
    private final PaymentRepository paymentRepository;
}

// 금지
@Autowired
private PaymentRepository paymentRepository;
```

### 트랜잭션
- 조회 전용 메서드: `@Transactional(readOnly = true)`
- 상태 변경 메서드: `@Transactional`
- refresh, findByIdWithUser 등 DB 접근이 있는 읽기 메서드도 반드시 `readOnly = true` 명시

### 응답 형식
- 성공: `ResponseEntity<ApiResponse<T>>` 반환
- 에러: `GlobalExceptionHandler`를 통한 전역 처리

---

## 로깅 정책

레이어별 로깅 수준을 일관되게 유지합니다. SLF4J `@Slf4j`를 사용하며, 모든 Service·Adapter·WebhookService·Security 클래스에 적용합니다.

| 레벨 | 사용 상황 | 예시 |
|------|-----------|------|
| `DEBUG` | Adapter 메서드 진입 시 (개발 환경 디버깅) | `log.debug("Charging via TOSS paymentKey={} amount={}", ...)` |
| `INFO` | 비즈니스 이벤트 완료 | `log.info("Payment completed orderId={}", orderId)` |
| `WARN` | 예상 가능한 실패, 무시된 웹훅, 인증 실패 | `log.warn("Webhook ignored: duplicate orderId={}", orderId)` |
| `ERROR` | 처리되지 않은 예외 (`GlobalExceptionHandler`) | `log.error("Unhandled exception", e)` |

### 로깅 규칙
- 민감 정보(비밀번호, 카드번호 전체, JWT 토큰 값) 로그 출력 금지
- 파라미터는 `key=value` 형식으로 포함: `orderId={}`, `userId={}`
- `catch (Exception e)`에서 stacktrace가 필요한 경우 `log.warn("...", e)` 형태로 포함
- Controller 계층에는 로그를 추가하지 않음 (Service에서 충분히 커버됨). 단, `WebhookController`는 예외 — 서명 검증 실패를 `WARN`으로 로깅 (Service 진입 전에 걸러지는 요청이라 Service 레이어 로그로 대체 불가)
- PG사 Client 클래스에는 로그를 추가하지 않음 (HTTP 레벨에서 Observable)

---

## Git 커밋 메시지

```
<타입>: <제목> (50자 이내)

<본문> (선택, 72자 줄바꿈)

<푸터> (선택)
```

### 타입
| 타입 | 설명 |
|------|------|
| `feat` | 새로운 기능 추가 |
| `fix` | 버그 수정 |
| `refactor` | 리팩토링 |
| `test` | 테스트 추가/수정 |
| `docs` | 문서 수정 |
| `chore` | 빌드/설정 변경 |

### 예시
```
feat: 결제 소유권 검증 로직 추가

- PaymentService 전 메서드에 userId 파라미터 추가
- findByIdWithUser JOIN FETCH 쿼리로 N+1 방지

Closes #42
```
