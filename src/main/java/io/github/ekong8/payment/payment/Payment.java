package io.github.ekong8.payment.payment;

import io.github.ekong8.payment.common.ApiException;
import io.github.ekong8.payment.common.ErrorCode;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 결제 한 건. 상태와 금액은 아래 메서드로만 바꿀 수 있습니다. */
@Entity
@Table(name = "payments")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String tid;

    private Long merchantId;

    private String orderNo;

    private String productName;

    /** 원 단위 정수. 소수 계산 오차가 생기는 double은 쓰지 않습니다. */
    private long amount;

    private long canceledAmount;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private PaymentStatus status;

    private String approveNo;

    private String declineReason;

    /** 결제할 때의 수수료율 */
    private int feeRateBp;

    private Instant createdAt;

    private Instant approvedAt;

    protected Payment() {
    }

    public void approve(String approveNo, int feeRateBp, Instant now) {
        this.status = PaymentStatus.APPROVED;
        this.approveNo = approveNo;
        this.approvedAt = now;
        this.feeRateBp = feeRateBp;
        this.declineReason = null;
    }

    public void decline(String reason) {
        this.status = PaymentStatus.DECLINED;
        this.declineReason = reason;
    }

    public void cancel(long cancelAmount) {
        if (status != PaymentStatus.APPROVED && status != PaymentStatus.PARTIAL_CANCELED) {
            throw new ApiException(ErrorCode.NOT_CANCELABLE);
        }
        if (cancelAmount > remainingAmount()) {
            throw new ApiException(ErrorCode.CANCEL_AMOUNT_EXCEEDED);
        }
        this.canceledAmount += cancelAmount;
        this.status = remainingAmount() == 0 ? PaymentStatus.CANCELED : PaymentStatus.PARTIAL_CANCELED;
    }

    /** 아직 승인되지 않았거나 거절된 결제만 승인을 (다시) 시도할 수 있습니다. */
    public boolean needsApproval() {
        return status == PaymentStatus.READY || status == PaymentStatus.DECLINED;
    }

    public long remainingAmount() {
        return amount - canceledAmount;
    }

    public Long getId() {
        return id;
    }

    public String getTid() {
        return tid;
    }

    public String getOrderNo() {
        return orderNo;
    }

    public String getProductName() {
        return productName;
    }

    public long getAmount() {
        return amount;
    }

    public long getCanceledAmount() {
        return canceledAmount;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public String getApproveNo() {
        return approveNo;
    }

    public String getDeclineReason() {
        return declineReason;
    }

    public int getFeeRateBp() {
        return feeRateBp;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getApprovedAt() {
        return approvedAt;
    }
}
