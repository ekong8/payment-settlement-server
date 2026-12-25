package io.github.ekong8.payment.payment;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** 취소 기록. 한 결제를 여러 번 나눠 취소할 수 있어 따로 저장합니다. */
@Entity
@Table(name = "payment_cancels")
public class PaymentCancel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long paymentId;

    private String cancelId;

    private long amount;

    private String reason;

    private Instant canceledAt;

    protected PaymentCancel() {
    }

    public PaymentCancel(Long paymentId, String cancelId, long amount, String reason, Instant canceledAt) {
        this.paymentId = paymentId;
        this.cancelId = cancelId;
        this.amount = amount;
        this.reason = reason;
        this.canceledAt = canceledAt;
    }

    public long getAmount() {
        return amount;
    }
}
