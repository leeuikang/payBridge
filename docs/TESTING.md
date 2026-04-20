# 테스트 가이드

## 테스트 철학

- 테스트는 문서다: 테스트를 읽으면 기능의 동작을 이해할 수 있어야 한다.
- 빠른 피드백: 테스트는 빠르게 실행되어야 한다.
- 신뢰할 수 있는 테스트: flaky test(간헐적 실패)는 즉시 수정한다.

---

## 테스트 종류

### 단위 테스트 (Unit Test)
- 대상: Service, Domain 로직
- 외부 의존성은 Mock 처리
- 빠르고 격리된 실행

### 통합 테스트 (Integration Test)
- 대상: Repository, Controller
- 실제 데이터베이스 또는 테스트용 DB 사용
- `@SpringBootTest` 또는 슬라이스 테스트 사용

### 슬라이스 테스트
- `@WebMvcTest`: Controller 계층만 로드
- `@DataJpaTest`: JPA Repository만 로드
- 전체 컨텍스트 로드 없이 특정 계층만 테스트

---

## 테스트 구조

### AAA 패턴 (Arrange-Act-Assert)

```java
@Test
void 결제_금액이_0원_이하면_예외가_발생한다() {
    // Arrange
    PaymentRequest request = PaymentRequest.builder()
        .amount(0)
        .currency("KRW")
        .build();

    // Act & Assert
    assertThatThrownBy(() -> paymentService.process(request))
        .isInstanceOf(InvalidPaymentAmountException.class)
        .hasMessage("결제 금액은 0원보다 커야 합니다.");
}
```

### 테스트 메서드 네이밍
- 한글 메서드명 허용 (명확성 우선)
- 형식: `{상황}_{기대결과}` 또는 `{메서드명}_{조건}_{기대결과}`

```java
// 예시
void 유효한_결제_요청이면_결제가_성공한다()
void process_whenAmountIsZero_throwsException()
```

---

## 테스트 작성 규칙

### 독립성
- 테스트 간 공유 상태 금지
- 각 테스트는 독립적으로 실행 가능해야 함
- `@BeforeEach`로 상태 초기화

### Mock 사용
```java
@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @InjectMocks
    private PaymentService paymentService;

    @Test
    void 결제_저장_성공() {
        // given
        Payment payment = Payment.builder().amount(10000).build();
        given(paymentRepository.save(any())).willReturn(payment);

        // when
        Payment result = paymentService.process(payment);

        // then
        assertThat(result.getAmount()).isEqualTo(10000);
        then(paymentRepository).should().save(any());
    }
}
```

### Controller 슬라이스 테스트
```java
@WebMvcTest(PaymentController.class)
class PaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PaymentService paymentService;

    @Test
    void 결제_요청_성공_시_201_반환() throws Exception {
        // given
        given(paymentService.process(any())).willReturn(paymentResponse());

        // when & then
        mockMvc.perform(post("/api/v1/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(validRequest())))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.data.id").exists());
    }
}
```

---

## 테스트 커버리지

| 계층 | 목표 커버리지 |
|------|--------------|
| Service (비즈니스 로직) | 80% 이상 |
| Controller | 주요 엔드포인트 100% |
| Repository | JPA 쿼리 메서드 위주 |
| Domain | 도메인 로직 100% |

---

## 테스트 실행

```bash
# 전체 테스트 실행
gradlew.bat test

# 특정 클래스만 실행
gradlew.bat test --tests "org.paybridge.service.PaymentServiceTest"

# 특정 메서드만 실행
gradlew.bat test --tests "org.paybridge.service.PaymentServiceTest.결제_금액이_0원_이하면_예외가_발생한다"

# 커버리지 리포트 생성 (JaCoCo 설정 시)
gradlew.bat test jacocoTestReport
```

---

## 테스트 데이터 관리

### 픽스처 / 빌더 사용
```java
// 테스트용 픽스처 클래스
public class PaymentFixture {
    public static Payment validPayment() {
        return Payment.builder()
            .amount(10000)
            .currency("KRW")
            .status(PaymentStatus.PENDING)
            .build();
    }
}
```

### DB 초기화
- `@Transactional`: 테스트 후 롤백
- `@Sql`: SQL 스크립트로 초기 데이터 설정
- H2 인메모리 DB를 테스트 환경에서 사용
