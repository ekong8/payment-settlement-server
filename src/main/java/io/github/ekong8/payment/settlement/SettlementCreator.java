package io.github.ekong8.payment.settlement;

import io.github.ekong8.payment.merchant.Merchant;
import io.github.ekong8.payment.merchant.MerchantRepository;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 가맹점 하나의 하루 정산을 만듭니다. */
@Component
public class SettlementCreator {

    private final MerchantRepository merchants;
    private final SettlementEntryRepository entries;
    private final SettlementRepository settlements;

    public SettlementCreator(MerchantRepository merchants, SettlementEntryRepository entries,
            SettlementRepository settlements) {
        this.merchants = merchants;
        this.entries = entries;
        this.settlements = settlements;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void create(Long merchantId, LocalDate baseDate) {
        // 가맹점을 잠가, 서버 여러 대가 동시에 실행돼도 한 곳씩 차례로 처리합니다.
        Merchant merchant = merchants.findByIdForUpdate(merchantId).orElseThrow();
        if (settlements.existsByMerchantIdAndBaseDate(merchantId, baseDate)) {
            return;
        }

        // 자정 무렵 늦게 저장되어 앞 정산에서 빠진 거래도 함께 가져옵니다.
        List<SettlementEntry> targets =
                entries.findByMerchantIdAndSettlementIdIsNullAndBusinessDateLessThanEqual(merchantId, baseDate);
        long carried = settlements.findFirstByMerchantIdOrderByBaseDateDesc(merchantId)
                .map(Settlement::amountToCarry).orElse(0L);

        Settlement settlement = settlements.save(new Settlement(merchantId, baseDate,
                BusinessDays.plus(baseDate, merchant.getSettleDays()), targets, carried));
        targets.forEach(entry -> entry.settledBy(settlement.getId()));
    }
}
