package io.github.ekong8.payment.payment;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByMerchantIdAndTid(Long merchantId, String tid);

    Slice<Payment> findByMerchantIdOrderByIdDesc(Long merchantId, Pageable pageable);

    /**
     * 처음 보는 주문이면 저장하고, 이미 있는 주문이면 아무것도 바꾸지 않습니다.
     * 같은 주문이 동시에 들어오면 뒤의 요청은 앞의 요청이 끝날 때까지 여기서 기다립니다.
     */
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO payments (tid, merchant_id, order_no, product_name, amount, status, created_at)
            VALUES (:tid, :merchantId, :orderNo, :productName, :amount, 'READY', :now)
            ON DUPLICATE KEY UPDATE id = id
            """)
    void insertIfAbsent(String tid, Long merchantId, String orderNo, String productName, long amount, Instant now);

    /** 행을 잠그고 읽습니다(SELECT ... FOR UPDATE). 처리가 끝날 때까지 다른 요청은 기다립니다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.merchantId = :merchantId and p.orderNo = :orderNo")
    Optional<Payment> findByOrderNoForUpdate(Long merchantId, String orderNo);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.merchantId = :merchantId and p.tid = :tid")
    Optional<Payment> findByTidForUpdate(Long merchantId, String tid);
}
