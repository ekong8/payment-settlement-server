CREATE TABLE merchants (
    id           BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    mid          VARCHAR(30)  NOT NULL,
    name         VARCHAR(50)  NOT NULL,
    api_key_hash CHAR(64)     NOT NULL,
    CONSTRAINT uk_merchants_mid UNIQUE (mid),
    CONSTRAINT uk_merchants_api_key UNIQUE (api_key_hash)
);

CREATE TABLE payments (
    id              BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    tid             VARCHAR(30)  NOT NULL,
    merchant_id     BIGINT       NOT NULL,
    order_no        VARCHAR(50)  NOT NULL,
    product_name    VARCHAR(100) NOT NULL,
    amount          BIGINT       NOT NULL,
    canceled_amount BIGINT       NOT NULL DEFAULT 0,
    status          VARCHAR(20)  NOT NULL,
    approve_no      VARCHAR(20)  NULL,
    decline_reason  VARCHAR(100) NULL,
    created_at      DATETIME(6)  NOT NULL,
    approved_at     DATETIME(6)  NULL,
    CONSTRAINT uk_payments_tid UNIQUE (tid),
    -- 한 가맹점에서 같은 주문번호는 한 번만 저장됩니다. (중복 결제 방지)
    CONSTRAINT uk_payments_order UNIQUE (merchant_id, order_no),
    CONSTRAINT fk_payments_merchant FOREIGN KEY (merchant_id) REFERENCES merchants (id),
    CONSTRAINT ck_payments_amount CHECK (amount > 0 AND canceled_amount BETWEEN 0 AND amount)
);

CREATE TABLE payment_cancels (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    payment_id  BIGINT       NOT NULL,
    cancel_id   VARCHAR(50)  NOT NULL,
    amount      BIGINT       NOT NULL,
    reason      VARCHAR(100) NOT NULL,
    canceled_at DATETIME(6)  NOT NULL,
    -- 같은 취소 요청이 두 번 와도 한 번만 처리됩니다.
    CONSTRAINT uk_payment_cancels UNIQUE (payment_id, cancel_id),
    CONSTRAINT fk_payment_cancels_payment FOREIGN KEY (payment_id) REFERENCES payments (id)
);
