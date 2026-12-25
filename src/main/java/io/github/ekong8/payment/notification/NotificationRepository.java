package io.github.ekong8.payment.notification;

import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByPaymentIdOrderById(Long paymentId);

    List<Notification> findByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAt(
            NotificationStatus status, Instant now, Limit limit);

    /**
     * 이 통보를 내가 보내겠다고 표시합니다. 서버가 여러 대여도 1을 돌려받은 한 곳만 보냅니다.
     * 보내는 도중 서버가 꺼지면 leaseUntil이 지난 뒤 다시 보냅니다.
     */
    @Transactional
    @Modifying
    @Query("""
            update Notification n set n.attempts = n.attempts + 1, n.nextAttemptAt = :leaseUntil
            where n.id = :id and n.attempts = :attempts and n.status = NotificationStatus.PENDING
            """)
    int claim(Long id, int attempts, Instant leaseUntil);

    @Transactional
    @Modifying
    @Query("""
            update Notification n set n.status = NotificationStatus.SENT, n.sentAt = :now, n.lastError = null
            where n.id = :id
            """)
    void markSent(Long id, Instant now);

    @Transactional
    @Modifying
    @Query("""
            update Notification n set n.status = :status, n.nextAttemptAt = :nextAttemptAt, n.lastError = :error
            where n.id = :id
            """)
    void markFailure(Long id, NotificationStatus status, Instant nextAttemptAt, String error);

    @Transactional
    @Modifying
    @Query("""
            update Notification n set n.status = NotificationStatus.PENDING, n.attempts = 0, n.nextAttemptAt = :now
            where n.eventId = :eventId and n.merchantId = :merchantId and n.status <> NotificationStatus.PENDING
            """)
    int requestResend(Long merchantId, String eventId, Instant now);
}
