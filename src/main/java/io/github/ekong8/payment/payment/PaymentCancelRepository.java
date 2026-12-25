package io.github.ekong8.payment.payment;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentCancelRepository extends JpaRepository<PaymentCancel, Long> {

    Optional<PaymentCancel> findByPaymentIdAndCancelId(Long paymentId, String cancelId);
}
