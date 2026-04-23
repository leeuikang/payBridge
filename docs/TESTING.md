# 테스트 가이드

## 테스트 철학

- 테스트는 문서다: 테스트를 읽으면 기능의 동작을 이해할 수 있어야 한다.
- 빠른 피드백: 테스트는 빠르게 실행되어야 한다.
- 신뢰할 수 있는 테스트: flaky test(간헐적 실패)는 즉시 수정한다.

---

## 테스트 종류

### 단위 테스트 (Unit Test)
- 대상: Service, Domain 로직
- `@ExtendWith(MockitoExtension.class)` 사용
- 외부 의존성은 Mock 처리
- 빠르고 격리된 실행

### Controller 테스트 (통합 슬라이스)
- 대상: Controller 계층 (HTTP 요청/응답, 인증/인가, DTO 변환)
- `@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)` 사용
- `@MockitoBean`으로 Service 레이어 mock 처리
- `MockMvc` + `SecurityMockMvcConfigurers.springSecurity()` 조합
- `@WebMvcTest`는 Security 설정을 일부 생략하므로, 이 프로젝트에서는 `@SpringBootTest` 방식 사용

### 도메인 단위 테스트
- 대상: Entity 도메인 메서드 (confirm, cancel, deactivate 등)
- Mock 없이 순수 Java 로직 검증

---

## 테스트 구조

### AAA 패턴 (Arrange-Act-Assert)

```java
@Test
void pay_다른_사용자의_주문이면_예외() {
    // Arrange
    Order order = Order.builder().user(buildUser(99L)).build();
    given(orderService.findByIdWithUser(1L)).willReturn(order);

    // Act & Assert
    assertThatThrownBy(() -> paymentService.pay(1L, request))
        .isInstanceOf(BusinessException.class)
        .extracting("errorCode")
        .isEqualTo(ErrorCode.ACCESS_DENIED);
}
```

### 테스트 메서드 네이밍
- 한글 메서드명 허용 (명확성 우선)
- 형식: `{메서드명}_{조건}_{기대결과}`

```java
void pay_유효한요청이면_결제가생성된다()
void cancel_다른사용자의결제이면_예외()
void deactivate_다른_사용자를_비활성화하면_예외가_발생한다()
```

---

## Service 단위 테스트

```java
@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private OrderService orderService;
    @Mock
    private PaymentGatewayFactory gatewayFactory;

    @InjectMocks
    private PaymentService paymentService;

    private User buildUser(Long id) {
        User user = User.builder().email("test@example.com").name("홍길동").password("encoded").build();
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    @Test
    void cancel_다른_사용자의_결제이면_예외() {
        // Arrange
        Payment payment = buildPaymentWithUser(PaymentStatus.COMPLETED);
        // payment.paymentMethod.user.id = 1L, 요청자 userId = 99L
        given(paymentRepository.findByIdWithUser(1L)).willReturn(Optional.of(payment));

        // Act & Assert
        assertThatThrownBy(() -> paymentService.cancel(99L, 1L))
            .isInstanceOf(BusinessException.class)
            .extracting("errorCode")
            .isEqualTo(ErrorCode.ACCESS_DENIED);
    }
}
```

**주의**: JPA Entity의 `id` 필드는 `@GeneratedValue`이므로 직접 설정 불가 — `ReflectionTestUtils.setField(entity, "id", value)` 사용.

---

## Controller 테스트

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class PaymentControllerTest {

    @Autowired
    private WebApplicationContext wac;

    @MockitoBean
    private PaymentService paymentService;

    private MockMvc mockMvc;
    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(wac)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        principal = new UserPrincipal(1L, "test@example.com", "encoded",
                List.of(new SimpleGrantedAuthority("ROLE_USER")), true);
    }

    @Test
    void pay_유효한요청이면_201을반환한다() throws Exception {
        // Arrange
        given(paymentService.pay(eq(1L), any())).willReturn(buildPayment());

        // Act & Assert
        mockMvc.perform(post("/api/v1/payments")
                        .with(user(principal))               // UserPrincipal 주입
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void pay_인증없이요청이면_401을반환한다() throws Exception {
        mockMvc.perform(post("/api/v1/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest())))
                .andExpect(status().isUnauthorized());
    }
}
```

**주요 포인트**:
- `@WithMockUser` 대신 `with(user(UserPrincipal))` 사용 — `principal.getId()`가 실제로 필요하기 때문
- `@MockBean` 대신 `@MockitoBean` 사용 (Spring Boot 4.x)
- 인증 없는 요청은 401 반환을 별도 테스트로 검증

---

## 테스트 작성 규칙

### 독립성
- 테스트 간 공유 상태 금지
- 각 테스트는 독립적으로 실행 가능해야 함
- `@BeforeEach`로 상태 초기화

### Mock 사용
- Service 테스트: `@Mock` + `@InjectMocks`
- Controller 테스트: `@MockitoBean` (Spring Context 안에서 교체)
- DB 접근이 없는 순수 로직은 Mock 없이 테스트

### 소유권 검증 테스트 필수 항목
소유권 체크가 있는 Service 메서드는 다음 시나리오를 반드시 테스트합니다:
- 본인 리소스 접근 → 정상 처리
- 타인 리소스 접근 → `ACCESS_DENIED` 예외

---

## 테스트 커버리지

| 계층 | 목표 커버리지 |
|------|--------------|
| Service (비즈니스 로직) | 80% 이상 |
| Controller | 주요 엔드포인트 100% (성공 + 401 + 주요 실패 케이스) |
| Domain | 도메인 로직 100% |
| Repository | JPA 쿼리 메서드 위주 |

---

## 테스트 실행

```bash
# 전체 테스트 실행 (Windows/Git Bash)
JAVA_HOME=/c/Users/leeuigang/.jdks/graalvm-jdk-17.0.12 ./gradlew.bat test

# 특정 클래스만 실행
JAVA_HOME=... ./gradlew.bat test --tests "org.paybridge.service.PaymentServiceTest"

# 특정 메서드만 실행
JAVA_HOME=... ./gradlew.bat test --tests "org.paybridge.service.PaymentServiceTest.cancel_다른_사용자의_결제이면_예외"

# 커버리지 리포트 생성 (JaCoCo 설정 시)
JAVA_HOME=... ./gradlew.bat test jacocoTestReport
```

---

## 테스트 데이터 관리

### 빌더 헬퍼 메서드
테스트 클래스 내부에 private 헬퍼 메서드로 테스트 객체를 생성합니다.

```java
private User buildUser(Long id) {
    User user = User.builder()
        .email("test@example.com")
        .name("홍길동")
        .password("encoded")
        .build();
    ReflectionTestUtils.setField(user, "id", id);
    return user;
}

private Payment buildPayment(PaymentStatus status) {
    User user = buildUser(1L);
    PaymentMethod method = PaymentMethod.builder().user(user).build();
    return Payment.builder()
        .paymentMethod(method)
        .amount(10000)
        .status(status)
        .build();
}
```

### DB 초기화
- `@Transactional`: 테스트 후 롤백
- H2 인메모리 DB를 테스트 환경에서 사용 (`application.properties` 기본 설정)
