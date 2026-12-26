package io.github.ekong8.payment.settlement;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 정산할 거래 한 줄. 결제는 양수, 취소는 음수입니다. */
@Entity
@Table(name = "settlement_entries")
public class SettlementEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long merchantId;

    private Long paymentId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private EntryType type;

    private long amount;

    private long fee;

    private long vat;

    private LocalDate businessDate;

    private Long settlementId;

    protected SettlementEntry() {
    }

    public SettlementEntry(Long merchantId, Long paymentId, EntryType type, long amount, Fees fees,
            LocalDate businessDate) {
        this.merchantId = merchantId;
        this.paymentId = paymentId;
        this.type = type;
        this.amount = amount;
        this.fee = fees.fee();
        this.vat = fees.vat();
        this.businessDate = businessDate;
    }

    public void settledBy(Long settlementId) {
        this.settlementId = settlementId;
    }

    public EntryType getType() {
        return type;
    }

    public long getAmount() {
        return amount;
    }

    public long getFee() {
        return fee;
    }

    public long getVat() {
        return vat;
    }
}
