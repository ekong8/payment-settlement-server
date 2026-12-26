package io.github.ekong8.payment.notification;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 1초마다 보낼 통보가 있는지 확인합니다. */
@Component
public class NotificationScheduler {

    private final NotificationSender sender;

    public NotificationScheduler(NotificationSender sender) {
        this.sender = sender;
    }

    @Scheduled(fixedDelay = 1000)
    void run() {
        sender.sendDue();
    }
}
