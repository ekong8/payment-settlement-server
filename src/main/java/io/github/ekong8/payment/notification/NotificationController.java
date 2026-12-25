package io.github.ekong8.payment.notification;

import io.github.ekong8.payment.common.ApiException;
import io.github.ekong8.payment.common.ErrorCode;
import io.github.ekong8.payment.merchant.ApiKeyInterceptor;
import io.github.ekong8.payment.merchant.Merchant;
import io.github.ekong8.payment.payment.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "결제통보")
@RestController
public class NotificationController {

    private final PaymentService paymentService;
    private final NotificationRepository notifications;

    public NotificationController(PaymentService paymentService, NotificationRepository notifications) {
        this.paymentService = paymentService;
        this.notifications = notifications;
    }

    @Operation(summary = "통보 내역 조회")
    @GetMapping("/v1/payments/{tid}/notifications")
    List<NotificationResponse> list(
            @Parameter(hidden = true) @RequestAttribute(ApiKeyInterceptor.MERCHANT) Merchant merchant,
            @PathVariable String tid) {
        Long paymentId = paymentService.get(merchant.getId(), tid).getId();
        return notifications.findByPaymentIdOrderById(paymentId).stream().map(NotificationResponse::from).toList();
    }

    @Operation(summary = "통보 다시 보내기", description = "이미 보냈거나 최종 실패한 통보를 다시 보냅니다.")
    @PostMapping("/v1/notifications/{eventId}/resend")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void resend(
            @Parameter(hidden = true) @RequestAttribute(ApiKeyInterceptor.MERCHANT) Merchant merchant,
            @PathVariable String eventId) {
        if (notifications.requestResend(merchant.getId(), eventId, Instant.now()) == 0) {
            throw new ApiException(ErrorCode.NOTIFICATION_NOT_RESENDABLE);
        }
    }
}
