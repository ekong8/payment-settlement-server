package io.github.ekong8.payment.payment;

import java.time.Instant;

public record PaymentResponse(
        String tid,
        String orderNo,
        String productName,
        PaymentStatus status,
        long amount,
        long canceledAmount,
        long remainingAmount,
        String approveNo,
        String declineReason,
        Instant createdAt,
        Instant approvedAt) {

    static PaymentResponse from(Payment payment) {
        return new PaymentResponse(
                payment.getTid(),
                payment.getOrderNo(),
                payment.getProductName(),
                payment.getStatus(),
                payment.getAmount(),
                payment.getCanceledAmount(),
                payment.remainingAmount(),
                payment.getApproveNo(),
                payment.getDeclineReason(),
                payment.getCreatedAt(),
                payment.getApprovedAt());
    }
}
