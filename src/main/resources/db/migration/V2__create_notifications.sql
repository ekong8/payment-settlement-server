ALTER TABLE merchants
    ADD COLUMN notify_url    VARCHAR(300) NULL,
    ADD COLUMN notify_secret VARCHAR(100) NULL;

-- 보낼 통보를 결제와 같은 트랜잭션에서 저장하고, 전송은 나중에 따로 합니다.
CREATE TABLE notifications (
    id              BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    event_id        CHAR(36)      NOT NULL,
    merchant_id     BIGINT        NOT NULL,
    payment_id      BIGINT        NOT NULL,
    type            VARCHAR(30)   NOT NULL,
    payload         VARCHAR(2000) NOT NULL,
    status          VARCHAR(20)   NOT NULL,
    attempts        INT           NOT NULL DEFAULT 0,
    next_attempt_at DATETIME(6)   NOT NULL,
    last_error      VARCHAR(200)  NULL,
    created_at      DATETIME(6)   NOT NULL,
    sent_at         DATETIME(6)   NULL,
    CONSTRAINT uk_notifications_event UNIQUE (event_id),
    CONSTRAINT fk_notifications_merchant FOREIGN KEY (merchant_id) REFERENCES merchants (id),
    CONSTRAINT fk_notifications_payment FOREIGN KEY (payment_id) REFERENCES payments (id),
    INDEX ix_notifications_due (status, next_attempt_at)
);
