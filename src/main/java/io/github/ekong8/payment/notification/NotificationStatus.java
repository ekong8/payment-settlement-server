package io.github.ekong8.payment.notification;

public enum NotificationStatus {
    /** 보내기 전이거나 다시 보낼 예정 */
    PENDING,
    /** 가맹점이 2xx로 응답함 */
    SENT,
    /** 정해진 횟수만큼 보냈지만 모두 실패함 */
    FAILED
}
