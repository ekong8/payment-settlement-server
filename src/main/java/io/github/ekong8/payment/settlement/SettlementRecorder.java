package io.github.ekong8.payment.settlement;

import io.github.ekong8.payment.payment.Payment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 결제와 취소를 정산할 거래로 남깁니다. 결제와 같은 트랜잭션에서만 실행됩니다. */
@Component
public class SettlementRecorder {

    private final SettlementEntryRepository entries;

    public SettlementRecorder(SettlementEntryRepository entries) {
        this.entries = entries;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordPayment(Long merchantId, Payment payment) {
        entries.save(new SettlementEntry(merchantId, payment.getId(), EntryType.PAYMENT, payment.getAmount(),
                Fees.of(payment.getAmount(), payment.getFeeRateBp()), BusinessDays.today()));
    }

    /** 이미 취소를 반영한 결제를 받습니다. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordCancel(Long merchantId, Payment payment, long cancelAmount) {
        long after = payment.remainingAmount();
        entries.save(new SettlementEntry(merchantId, payment.getId(), EntryType.CANCEL, -cancelAmount,
                Fees.refund(after + cancelAmount, after, payment.getFeeRateBp()), BusinessDays.today()));
    }
}
