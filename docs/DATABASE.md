# 데이터베이스 설계

## ERD

```
users
 │
 ├──< orders ──< order_items
 │
 └──< payment_methods
          │
          └──< payments >── orders
```

## 테이블 관계

| 관계 | 설명 |
|------|------|
| `users` 1 : N `orders` | 한 유저가 여러 주문 |
| `orders` 1 : N `order_items` | 한 주문에 여러 상품 |
| `users` 1 : N `payment_methods` | 한 유저가 여러 결제수단 등록 |
| `orders` 1 : 1 `payments` | 한 주문에 하나의 결제 |
| `payment_methods` 1 : N `payments` | 한 결제수단으로 여러 결제 |

---

## 테이블 정의

### users
| 컬럼 | 타입 | 제약조건 | 설명 |
|------|------|----------|------|
| id | BIGINT | PK, AUTO_INCREMENT | 사용자 ID |
| email | VARCHAR(100) | UNIQUE, NOT NULL | 이메일 |
| name | VARCHAR(50) | NOT NULL | 이름 |
| password | VARCHAR(255) | NOT NULL | BCrypt 암호화 비밀번호 (평문 저장 금지) |
| active | TINYINT(1) | NOT NULL, DEFAULT 1 | 활성화 여부 (deactivate 시 0) |
| created_at | DATETIME | NOT NULL | 생성일시 |
| updated_at | DATETIME | NOT NULL | 수정일시 |

### orders
| 컬럼 | 타입 | 제약조건 | 설명 |
|------|------|----------|------|
| id | BIGINT | PK, AUTO_INCREMENT | 주문 ID |
| user_id | BIGINT | FK → users.id, NOT NULL | 주문자 |
| status | VARCHAR(20) | NOT NULL | 주문 상태 (OrderStatus enum) |
| total_amount | INT | NOT NULL | 총 결제금액 |
| shipping_address | VARCHAR(200) | NOT NULL | 배송지 |
| created_at | DATETIME | NOT NULL | 주문일시 |
| updated_at | DATETIME | NOT NULL | 수정일시 |

### order_items
| 컬럼 | 타입 | 제약조건 | 설명 |
|------|------|----------|------|
| id | BIGINT | PK, AUTO_INCREMENT | 주문상품 ID |
| order_id | BIGINT | FK → orders.id, NOT NULL | 주문 ID |
| product_id | BIGINT | NOT NULL | 상품 ID |
| quantity | INT | NOT NULL | 수량 |
| unit_price | INT | NOT NULL | 단가 |
| subtotal | INT | NOT NULL | 소계 (quantity × unit_price) |

### payment_methods
| 컬럼 | 타입 | 제약조건 | 설명 |
|------|------|----------|------|
| id | BIGINT | PK, AUTO_INCREMENT | 결제수단 ID |
| user_id | BIGINT | FK → users.id, NOT NULL | 소유 유저 |
| type | VARCHAR(20) | NOT NULL | 결제수단 타입 (PaymentMethodType enum) |
| gateway_provider | VARCHAR(20) | NOT NULL | PG사 구분 (PaymentGatewayProvider enum) |
| masked_number | VARCHAR(20) | | 마스킹된 카드/계좌번호 |
| bank_code | VARCHAR(10) | | 은행 코드 (계좌이체/가상계좌) |
| is_default | TINYINT(1) | NOT NULL, DEFAULT 0 | 기본 결제수단 여부 |
| created_at | DATETIME | NOT NULL | 등록일시 |
| updated_at | DATETIME | NOT NULL | 수정일시 |

### payments
| 컬럼 | 타입 | 제약조건 | 설명 |
|------|------|----------|------|
| id | BIGINT | PK, AUTO_INCREMENT | 결제 ID |
| order_id | BIGINT | FK → orders.id, UNIQUE, NOT NULL | 주문 ID (1:1) |
| payment_method_id | BIGINT | FK → payment_methods.id, NOT NULL | 결제수단 |
| amount | INT | NOT NULL | 결제금액 |
| status | VARCHAR(20) | NOT NULL | 결제 상태 (PaymentStatus enum) |
| gateway_payment_key | VARCHAR(200) | | PG사 취소 요청에 사용하는 식별자 (승인 성공 시 PG별 canonical 값으로 갱신될 수 있음) |
| gateway_transaction_id | VARCHAR(200) | | PG가 확정한 canonical 거래ID. 표시/대사(reconciliation) 전용, 취소 요청에는 사용하지 않음 |
| paid_at | DATETIME | | 결제 완료일시 |
| created_at | DATETIME | NOT NULL | 생성일시 |
| updated_at | DATETIME | NOT NULL | 수정일시 |

---

## DDL

```sql
CREATE TABLE users (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    email        VARCHAR(100) NOT NULL,
    name         VARCHAR(50)  NOT NULL,
    password     VARCHAR(255) NOT NULL,
    active       TINYINT(1)   NOT NULL DEFAULT 1,
    created_at   DATETIME     NOT NULL,
    updated_at   DATETIME     NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_users_email (email)
);

CREATE TABLE orders (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    user_id          BIGINT       NOT NULL,
    status           VARCHAR(20)  NOT NULL,
    total_amount     INT          NOT NULL,
    shipping_address VARCHAR(200) NOT NULL,
    created_at       DATETIME     NOT NULL,
    updated_at       DATETIME     NOT NULL,
    PRIMARY KEY (id),
    FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE order_items (
    id         BIGINT NOT NULL AUTO_INCREMENT,
    order_id   BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity   INT    NOT NULL,
    unit_price INT    NOT NULL,
    subtotal   INT    NOT NULL,
    PRIMARY KEY (id),
    FOREIGN KEY (order_id) REFERENCES orders (id)
);

CREATE TABLE payment_methods (
    id               BIGINT      NOT NULL AUTO_INCREMENT,
    user_id          BIGINT      NOT NULL,
    type             VARCHAR(20) NOT NULL,
    gateway_provider VARCHAR(20) NOT NULL,
    masked_number    VARCHAR(20),
    bank_code        VARCHAR(10),
    is_default       TINYINT(1)  NOT NULL DEFAULT 0,
    created_at       DATETIME    NOT NULL,
    updated_at       DATETIME    NOT NULL,
    PRIMARY KEY (id),
    FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE payments (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    order_id            BIGINT       NOT NULL,
    payment_method_id   BIGINT       NOT NULL,
    amount              INT          NOT NULL,
    status              VARCHAR(20)  NOT NULL,
    gateway_payment_key VARCHAR(200),
    gateway_transaction_id VARCHAR(200),
    paid_at             DATETIME,
    created_at          DATETIME     NOT NULL,
    updated_at          DATETIME     NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_payments_order_id (order_id),
    FOREIGN KEY (order_id)          REFERENCES orders (id),
    FOREIGN KEY (payment_method_id) REFERENCES payment_methods (id)
);
```

---

## 인덱스 전략

`schema.sql`에 실제로 생성되는 인덱스는 아래 두 개뿐이다(`UNIQUE KEY` 제약이 곧 인덱스).

| 테이블 | 인덱스 컬럼 | 이유 |
|--------|-------------|------|
| `users` | `email` (UNIQUE, `uq_users_email`) | 로그인 시 이메일로 조회 |
| `payments` | `order_id` (UNIQUE, `uq_payments_order_id`) | 주문별 결제 단건 조회, 중복 결제 방지 |

`orders.user_id`, `payment_methods.user_id`는 FK 제약만 걸려 있고 별도 인덱스는 생성되지 않는다.
사용자별 주문/결제수단 목록 조회(`findByUserId`)가 빈번해지면 `CREATE INDEX idx_orders_user_id ON orders(user_id)` 등 추가를 검토한다.

---

## 주요 JPA 쿼리 메서드

### OrderRepository
```java
// 소유권 확인 (User만 JOIN FETCH)
@Query("SELECT o FROM Order o JOIN FETCH o.user WHERE o.id = :id")
Optional<Order> findByIdWithUser(@Param("id") Long id);

// 단건 조회 응답 (User + OrderItems 모두 JOIN FETCH)
@Query("SELECT o FROM Order o JOIN FETCH o.user LEFT JOIN FETCH o.orderItems WHERE o.id = :id")
Optional<Order> findByIdWithDetails(@Param("id") Long id);

// 목록 페이지 조회 (컬렉션 fetch join과 페이징을 함께 쓰면 Hibernate가 메모리에서 페이징하므로,
// 이 쿼리는 orderItems 없이 ID만 페이지 단위로 확정한다)
Page<Order> findByUserId(Long userId, Pageable pageable);

// 위에서 확정된 페이지의 ID로 User + OrderItems를 재조회 (N+1 방지, DISTINCT로 카르테시안 곱 제거)
@Query("SELECT DISTINCT o FROM Order o JOIN FETCH o.user LEFT JOIN FETCH o.orderItems WHERE o.id IN :ids")
List<Order> findByIdInWithItems(@Param("ids") List<Long> ids);
```

### PaymentRepository
```java
// 결제 소유권 확인 (PaymentMethod → User 체인 JOIN FETCH)
@Query("SELECT p FROM Payment p JOIN FETCH p.paymentMethod pm JOIN FETCH pm.user WHERE p.id = :id")
Optional<Payment> findByIdWithUser(@Param("id") Long id);

// 주문에 대한 결제 존재 여부 확인 (pay() 중복 결제 방지)
Optional<Payment> findByOrderId(Long orderId);

// 상태별 조회 (운영팀이 PROCESSING 장기 미해결 건 등을 조회할 때 사용)
List<Payment> findByStatus(PaymentStatus status);
```

### PaymentMethodRepository
```java
List<PaymentMethod> findByUserId(Long userId);

// 기본 결제수단 일괄 해제 (동시성 이슈 방지를 위해 단일 UPDATE로 처리)
@Modifying
@Query("UPDATE PaymentMethod pm SET pm.isDefault = false WHERE pm.user.id = :userId")
void clearDefaultByUserId(@Param("userId") Long userId);

// 소유권 확인 (User JOIN FETCH)
@Query("SELECT pm FROM PaymentMethod pm JOIN FETCH pm.user WHERE pm.id = :id")
Optional<PaymentMethod> findByIdWithUser(@Param("id") Long id);
```

### UserRepository
```java
Optional<User> findByEmail(String email);

// 회원가입 시 이메일 중복 확인
boolean existsByEmail(String email);
```

---

## 로컬 개발 환경 (H2)

`application.properties`에서 H2 인메모리 DB를 사용하고, `schema.sql`로 테이블 자동 생성.

```properties
spring.datasource.url=jdbc:h2:mem:paybridge;MODE=MySQL
spring.datasource.driver-class-name=org.h2.Driver
spring.h2.console.enabled=true
spring.jpa.hibernate.ddl-auto=none
spring.sql.init.mode=always
```

> `MODE=MySQL` 설정 시 위 DDL을 H2에서도 그대로 사용 가능.
