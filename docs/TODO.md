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

## 3단계 — 레포지토리 (`repository/`)

엔티티 기반으로 작성.

- [ ] `repository/UserRepository.java`
- [ ] `repository/OrderRepository.java`
- [ ] `repository/PaymentRepository.java`
- [ ] `repository/PaymentMethodRepository.java`

---

## 4단계 — 예외 처리 (`exception/`)

서비스 작성 전에 예외 구조 확립.

- [ ] `exception/PaymentException.java` — 커스텀 예외
- [ ] `exception/OrderException.java`
- [ ] `exception/ErrorResponse.java` — 에러 응답 DTO
- [ ] `exception/GlobalExceptionHandler.java` — `@ControllerAdvice`

---

## 5단계 — 서비스 (`service/`)

핵심 비즈니스 로직 구현.

- [ ] `service/UserService.java`
- [ ] `service/OrderService.java`
- [ ] `service/PaymentService.java`
- [ ] `service/PaymentMethodService.java`

---

## 6단계 — 컨트롤러 (`controller/`)

서비스 완성 후 REST 엔드포인트 노출.

- [ ] `controller/UserController.java`
- [ ] `controller/OrderController.java`
- [ ] `controller/PaymentController.java`
- [ ] `controller/PaymentMethodController.java`

---

## 7단계 — 보안 (`config/`)

기본 기능 완성 후 인증/인가 적용.

- [ ] `build.gradle` — spring-boot-starter-security 의존성 추가
- [ ] `config/SecurityConfig.java` — 인증/인가 설정

---

## 8단계 — 테스트

각 단계 완료 시 병행 작성 권장.

- [ ] 단위 테스트 — Service 계층 (`@ExtendWith(MockitoExtension.class)`)
- [ ] 슬라이스 테스트 — Controller 계층 (`@WebMvcTest`)
- [ ] 통합 테스트 — 전체 흐름 (`@SpringBootTest`)
