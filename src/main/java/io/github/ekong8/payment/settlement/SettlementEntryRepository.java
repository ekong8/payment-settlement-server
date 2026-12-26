package io.github.ekong8.payment.settlement;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SettlementEntryRepository extends JpaRepository<SettlementEntry, Long> {

    /** 아직 정산하지 않은 거래가 있는 가맹점과 날짜를 오래된 순서로 찾습니다. */
    @Query("""
            select distinct new io.github.ekong8.payment.settlement.SettlementEntryRepository$Target(e.merchantId, e.businessDate)
            from SettlementEntry e
            where e.settlementId is null and e.businessDate <= :lastDate
              and not exists (select 1 from Settlement s where s.merchantId = e.merchantId and s.baseDate = e.businessDate)
            order by e.merchantId, e.businessDate
            """)
    List<Target> findTargets(LocalDate lastDate);

    List<SettlementEntry> findByMerchantIdAndSettlementIdIsNullAndBusinessDateLessThanEqual(
            Long merchantId, LocalDate baseDate);

    record Target(Long merchantId, LocalDate baseDate) {
    }
}
