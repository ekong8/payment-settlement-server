package io.github.ekong8.payment.notification;

import java.time.Instant;

public record NotificationResponse(
        String eventId,
        NotificationType type,
        NotificationStatus status,
        int attempts,
        String lastError,
        Instant createdAt,
        Instant sentAt,
        Instant nextAttemptAt) {

    static NotificationResponse from(Notification n) {
        return new NotificationResponse(n.getEventId(), n.getType(), n.getStatus(), n.getAttempts(), n.getLastError(),
                n.getCreatedAt(), n.getSentAt(),
                n.getStatus() == NotificationStatus.PENDING ? n.getNextAttemptAt() : null);
    }
}
