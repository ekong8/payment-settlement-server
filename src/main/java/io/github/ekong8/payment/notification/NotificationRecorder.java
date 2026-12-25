package io.github.ekong8.payment.notification;

import io.github.ekong8.payment.merchant.Merchant;
import io.github.ekong8.payment.merchant.MerchantRepository;
import io.github.ekong8.payment.payment.Payment;
import io.github.ekong8.payment.payment.PaymentStatus;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * 보낼 통보를 저장합니다. 결제와 같은 트랜잭션에서만 실행됩니다(MANDATORY).
 * 그래서 결제가 저장되면 통보도 반드시 남고, 결제가 취소(롤백)되면 통보도 남지 않습니다.
 */
@Component
public class NotificationRecorder {

    private final MerchantRepository merchants;
    private final NotificationRepository notifications;
    private final JsonMapper jsonMapper;

    public NotificationRecorder(MerchantRepository merchants, NotificationRepository notifications,
            JsonMapper jsonMapper) {
        this.merchants = merchants;
        this.notifications = notifications;
        this.jsonMapper = jsonMapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Long merchantId, NotificationType type, Payment payment) {
        Merchant merchant = merchants.findById(merchantId).orElseThrow();
        if (!merchant.receivesNotifications()) {
            return;
        }
        String eventId = UUID.randomUUID().toString();
        Instant now = Instant.now();
        String payload = jsonMapper.writeValueAsString(new Payload(eventId, type, merchant.getMid(),
                payment.getTid(), payment.getOrderNo(), payment.getStatus(), payment.getAmount(),
                payment.getCanceledAmount(), payment.remainingAmount(), payment.getApproveNo(), now));
        notifications.save(new Notification(eventId, merchantId, payment.getId(), type, payload, now));
    }

    record Payload(String eventId, NotificationType type, String mid, String tid, String orderNo,
            PaymentStatus status, long amount, long canceledAmount, long remainingAmount, String approveNo,
            Instant occurredAt) {
    }
}
