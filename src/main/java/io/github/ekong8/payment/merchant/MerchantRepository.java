package io.github.ekong8.payment.merchant;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MerchantRepository extends JpaRepository<Merchant, Long> {

    Optional<Merchant> findByApiKeyHash(String apiKeyHash);

    Optional<Merchant> findByMid(String mid);
}
