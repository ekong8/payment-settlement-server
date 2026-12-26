package io.github.ekong8.payment.settlement;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** 한 가맹점의 하루 정산. */
@Entity
@Table(name = "settlements")
public class Settlement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long merchantId;

    /** 거래일 */
    private LocalDate baseDate;

    /** 지급 예정일 */
    private LocalDate payDate;

    private long salesAmount;

    private long cancelAmount;

    private long fee;

    private long vat;

    /** 앞 정산에서 넘어온 금액. 0 또는 음수입니다. */
    private long carriedAmount;

    /** 최종 금액. 음수면 지급하지 않고 다음 정산으로 넘깁니다. */
    private long totalAmount;

    private Instant createdAt;

    protected Settlement() {
    }

    public Settlement(Long merchantId, LocalDate baseDate, LocalDate payDate, List<SettlementEntry> entries,
            long carriedAmount) {
        this.merchantId = merchantId;
        this.baseDate = baseDate;
        this.payDate = payDate;
        for (SettlementEntry entry : entries) {
            if (entry.getType() == EntryType.PAYMENT) {
                salesAmount += entry.getAmount();
            } else {
                cancelAmount -= entry.getAmount();
            }
            fee += entry.getFee();
            vat += entry.getVat();
        }
        this.carriedAmount = carriedAmount;
        this.totalAmount = salesAmount - cancelAmount - fee - vat + carriedAmount;
        this.createdAt = Instant.now();
    }

    public long payoutAmount() {
        return Math.max(totalAmount, 0);
    }

    /** 다음 정산으로 넘길 금액. 0 또는 음수입니다. */
    public long amountToCarry() {
        return Math.min(totalAmount, 0);
    }

    public Long getId() {
        return id;
    }

    public LocalDate getBaseDate() {
        return baseDate;
    }

    public LocalDate getPayDate() {
        return payDate;
    }

    public long getSalesAmount() {
        return salesAmount;
    }

    public long getCancelAmount() {
        return cancelAmount;
    }

    public long getFee() {
        return fee;
    }

    public long getVat() {
        return vat;
    }

    public long getCarriedAmount() {
        return carriedAmount;
    }
}
