# 코딩 컨벤션

## 네이밍 규칙

### 클래스
- **PascalCase** 사용
- 역할이 명확히 드러나는 이름 사용
- 예: `PaymentService`, `TransactionRepository`, `UserController`

### 메서드 / 변수
- **camelCase** 사용
- 동사로 시작하는 메서드명
- 예: `findById()`, `processPayment()`, `isActive`

### 상수
- **UPPER_SNAKE_CASE** 사용
- 예: `MAX_RETRY_COUNT`, `DEFAULT_TIMEOUT_SECONDS`

### 패키지
- **소문자** 사용, 단어 구분 없이 연속으로 작성
- 예: `org.paybridge.payment`, `org.paybridge.user`

---

## 파일 구조

```
src/
├── main/
│   ├── java/org/paybridge/
│   │   ├── controller/     # REST API 엔드포인트
│   │   ├── service/        # 비즈니스 로직
│   │   ├── repository/     # 데이터 접근 계층
│   │   ├── domain/         # 엔티티 및 도메인 모델
│   │   ├── dto/            # 요청/응답 DTO
│   │   ├── config/         # 설정 클래스
│   │   └── exception/      # 커스텀 예외
│   └── resources/
│       ├── application.properties
│       └── application-{profile}.properties
└── test/
    └── java/org/paybridge/
```

---

## 코드 스타일

### 들여쓰기 및 포맷
- 들여쓰기: 스페이스 4칸
- 줄 길이: 최대 120자
- 중괄호: K&R 스타일 (같은 줄에 여는 중괄호)

```java
// 올바른 예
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
- 공개 API에는 Javadoc 작성
- 복잡한 비즈니스 로직에는 인라인 주석 추가
- 자명한 코드에는 주석 불필요
- TODO 주석 형식: `// TODO(작성자): 설명`

---

## Spring Boot 관련 컨벤션

### 어노테이션 순서
```java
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

### 응답 형식
- 성공: `ResponseEntity<T>` 반환
- 에러: `@ControllerAdvice`를 통한 전역 처리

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
feat: 결제 요청 API 구현

- POST /api/v1/payments 엔드포인트 추가
- 결제 금액 유효성 검증 로직 포함

Closes #12
```
