package io.github.ekong8.payment.payment;

public enum PaymentStatus {
    /** 저장됨, 아직 승인 전 */
    READY,
    /** 승인됨 */
    APPROVED,
    /** 카드사 거절 */
    DECLINED,
    /** 일부 금액 취소됨 */
    PARTIAL_CANCELED,
    /** 전액 취소됨 */
    CANCELED
}
