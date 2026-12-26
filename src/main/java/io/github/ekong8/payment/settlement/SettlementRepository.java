package io.github.ekong8.payment.settlement;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SettlementRepository extends JpaRepository<Settlement, Long> {

    boolean existsByMerchantIdAndBaseDate(Long merchantId, LocalDate baseDate);

    Optional<Settlement> findFirstByMerchantIdOrderByBaseDateDesc(Long merchantId);

    List<Settlement> findByMerchantIdAndBaseDateBetweenOrderByBaseDateDesc(Long merchantId, LocalDate from, LocalDate to);
}
