CREATE TABLE IF NOT EXISTS users (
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

CREATE TABLE IF NOT EXISTS orders (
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

CREATE TABLE IF NOT EXISTS order_items (
    id         BIGINT NOT NULL AUTO_INCREMENT,
    order_id   BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity   INT    NOT NULL,
    unit_price INT    NOT NULL,
    subtotal   INT    NOT NULL,
    PRIMARY KEY (id),
    FOREIGN KEY (order_id) REFERENCES orders (id)
);

CREATE TABLE IF NOT EXISTS payment_methods (
    id            BIGINT      NOT NULL AUTO_INCREMENT,
    user_id       BIGINT      NOT NULL,
    type             VARCHAR(20) NOT NULL,
    gateway_provider VARCHAR(20) NOT NULL,
    masked_number    VARCHAR(20),
    bank_code        VARCHAR(10),
    is_default    TINYINT(1)  NOT NULL DEFAULT 0,
    created_at    DATETIME    NOT NULL,
    updated_at    DATETIME    NOT NULL,
    PRIMARY KEY (id),
    FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS payments (
    id                BIGINT      NOT NULL AUTO_INCREMENT,
    order_id          BIGINT      NOT NULL,
    payment_method_id BIGINT      NOT NULL,
    amount            INT         NOT NULL,
    status                VARCHAR(20)  NOT NULL,
    gateway_payment_key   VARCHAR(200),
    gateway_transaction_id VARCHAR(200),
    paid_at               DATETIME,
    created_at        DATETIME    NOT NULL,
    updated_at        DATETIME    NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_payments_order_id (order_id),
    FOREIGN KEY (order_id)          REFERENCES orders (id),
    FOREIGN KEY (payment_method_id) REFERENCES payment_methods (id)
);
