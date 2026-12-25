package io.github.ekong8.payment.notification;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** 1초마다 보낼 통보가 있는지 확인합니다. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.notification-scheduler", havingValue = "true", matchIfMissing = true)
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
