ALTER TABLE merchants
    ADD COLUMN fee_rate_bp INT NOT NULL DEFAULT 300, -- 수수료율. 1bp = 0.01%, 300 = 3%
    ADD COLUMN settle_days INT NOT NULL DEFAULT 3;   -- 거래일에서 며칠(영업일) 뒤에 지급하는지

-- 결제할 때의 수수료율을 남겨 둡니다. 나중에 계약이 바뀌어도 이 결제의 취소에는 같은 수수료율을 씁니다.
ALTER TABLE payments
    ADD COLUMN fee_rate_bp INT NOT NULL DEFAULT 0;

CREATE TABLE settlements (
    id             BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    merchant_id    BIGINT      NOT NULL,
    base_date      DATE        NOT NULL,
    pay_date       DATE        NOT NULL,
    sales_amount   BIGINT      NOT NULL,
    cancel_amount  BIGINT      NOT NULL,
    fee            BIGINT      NOT NULL,
    vat            BIGINT      NOT NULL,
    carried_amount BIGINT      NOT NULL,
    total_amount   BIGINT      NOT NULL,
    created_at     DATETIME(6) NOT NULL,
    -- 한 가맹점의 하루 정산은 한 번만 만들어집니다.
    CONSTRAINT uk_settlements_day UNIQUE (merchant_id, base_date),
    CONSTRAINT fk_settlements_merchant FOREIGN KEY (merchant_id) REFERENCES merchants (id)
);

-- 결제는 +, 취소는 -로 한 줄씩 쌓고 고치지 않습니다. 정산은 이 줄들의 합계입니다.
CREATE TABLE settlement_entries (
    id            BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    merchant_id   BIGINT      NOT NULL,
    payment_id    BIGINT      NOT NULL,
    type          VARCHAR(20) NOT NULL,
    amount        BIGINT      NOT NULL,
    fee           BIGINT      NOT NULL,
    vat           BIGINT      NOT NULL,
    business_date DATE        NOT NULL,
    settlement_id BIGINT      NULL,
    CONSTRAINT fk_entries_merchant FOREIGN KEY (merchant_id) REFERENCES merchants (id),
    CONSTRAINT fk_entries_payment FOREIGN KEY (payment_id) REFERENCES payments (id),
    CONSTRAINT fk_entries_settlement FOREIGN KEY (settlement_id) REFERENCES settlements (id),
    INDEX ix_entries_unsettled (merchant_id, settlement_id, business_date)
);
