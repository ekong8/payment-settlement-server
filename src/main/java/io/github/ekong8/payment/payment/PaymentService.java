package io.github.ekong8.payment.payment;

import io.github.ekong8.payment.common.ApiException;
import io.github.ekong8.payment.common.ErrorCode;
import io.github.ekong8.payment.merchant.Merchant;
import io.github.ekong8.payment.notification.NotificationRecorder;
import io.github.ekong8.payment.notification.NotificationType;
import io.github.ekong8.payment.settlement.SettlementRecorder;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentService {

    private static final int PAGE_SIZE = 20;

    private final PaymentRepository payments;
    private final PaymentCancelRepository cancels;
    private final CardApprover cardApprover;
    private final NotificationRecorder notifications;
    private final SettlementRecorder settlements;

    public PaymentService(PaymentRepository payments, PaymentCancelRepository cancels, CardApprover cardApprover,
            NotificationRecorder notifications, SettlementRecorder settlements) {
        this.payments = payments;
        this.cancels = cancels;
        this.cardApprover = cardApprover;
        this.notifications = notifications;
        this.settlements = settlements;
    }

    /** 결제 승인. 같은 주문번호로 여러 번 요청해도 한 번만 결제됩니다. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Payment pay(Merchant merchant, PayRequest request) {
        Long merchantId = merchant.getId();
        payments.insertIfAbsent(newTid(), merchantId, request.orderNo(), request.productName(),
                request.amount(), Instant.now());
        Payment payment = payments.findByOrderNoForUpdate(merchantId, request.orderNo()).orElseThrow();

        if (payment.getAmount() != request.amount()) {
            throw new ApiException(ErrorCode.ORDER_AMOUNT_MISMATCH);
        }
        if (!payment.needsApproval()) {
            return payment; // 이미 결제된 주문이면 다시 결제하지 않고 기존 결과를 돌려줍니다.
        }

        CardApprover.Result result = cardApprover.approve(request.card(), request.amount());
        if (result.approved()) {
            payment.approve(result.approveNo(), merchant.getFeeRateBp(), Instant.now());
            settlements.recordPayment(merchantId, payment);
            notifications.record(merchantId, NotificationType.PAYMENT_APPROVED, payment);
        } else {
            payment.decline(result.declineReason());
        }
        return payment;
    }

    /** 결제 취소. 행을 잠근 채 남은 금액을 확인하므로 동시에 취소해도 결제 금액을 넘지 않습니다. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Payment cancel(Long merchantId, String tid, CancelRequest request) {
        Payment payment = payments.findByTidForUpdate(merchantId, tid)
                .orElseThrow(() -> new ApiException(ErrorCode.PAYMENT_NOT_FOUND));

        var previous = cancels.findByPaymentIdAndCancelId(payment.getId(), request.cancelId());
        if (previous.isPresent()) {
            if (previous.get().getAmount() != request.amount()) {
                throw new ApiException(ErrorCode.CANCEL_ID_REUSED);
            }
            return payment; // 이미 처리한 취소 요청입니다.
        }

        payment.cancel(request.amount());
        cancels.save(new PaymentCancel(payment.getId(), request.cancelId(), request.amount(), request.reason(),
                Instant.now()));
        settlements.recordCancel(merchantId, payment, request.amount());
        notifications.record(merchantId, NotificationType.PAYMENT_CANCELED, payment);
        return payment;
    }

    @Transactional(readOnly = true)
    public Payment get(Long merchantId, String tid) {
        return payments.findByMerchantIdAndTid(merchantId, tid)
                .orElseThrow(() -> new ApiException(ErrorCode.PAYMENT_NOT_FOUND));
    }

    /** 최근 결제부터 20건씩 */
    @Transactional(readOnly = true)
    public Slice<Payment> list(Long merchantId, int page) {
        return payments.findByMerchantIdOrderByIdDesc(merchantId, PageRequest.of(page, PAGE_SIZE));
    }

    private static String newTid() {
        return "T" + UUID.randomUUID().toString().replace("-", "").substring(0, 24).toUpperCase();
    }
}
