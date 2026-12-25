package io.github.ekong8.payment.notification;

import io.github.ekong8.payment.merchant.Merchant;
import io.github.ekong8.payment.merchant.MerchantRepository;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;

/** 보낼 시간이 된 통보를 가맹점에 보내고 결과를 기록합니다. */
@Component
public class NotificationSender {

    /** 실패하면 1분, 5분, 30분, 2시간 뒤에 다시 보냅니다. 처음을 포함해 모두 5번 시도합니다. */
    static final List<Duration> RETRY_DELAYS = List.of(
            Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(30), Duration.ofHours(2));

    private static final Logger log = LoggerFactory.getLogger(NotificationSender.class);
    private static final int BATCH_SIZE = 20;
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final Duration LEASE = Duration.ofMinutes(1);

    private final NotificationRepository notifications;
    private final MerchantRepository merchants;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    public NotificationSender(NotificationRepository notifications, MerchantRepository merchants) {
        this.notifications = notifications;
        this.merchants = merchants;
    }

    public void sendDue() {
        List<Notification> due = notifications.findByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAt(
                NotificationStatus.PENDING, Instant.now(), Limit.of(BATCH_SIZE));
        // 응답이 느린 가맹점 때문에 다른 가맹점이 기다리지 않도록 동시에 보냅니다.
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            due.forEach(notification -> executor.submit(() -> send(notification)));
        }
    }

    private void send(Notification notification) {
        try {
            if (notifications.claim(notification.getId(), notification.getAttempts(), Instant.now().plus(LEASE)) == 0) {
                return; // 다른 서버가 먼저 가져갔습니다.
            }
            // 가맹점의 응답을 기다리는 동안 DB를 붙잡지 않도록 트랜잭션 밖에서 보냅니다.
            String error = post(notification);
            if (error == null) {
                notifications.markSent(notification.getId(), Instant.now());
            } else {
                recordFailure(notification, error);
            }
        } catch (RuntimeException e) {
            log.error("통보 처리 중 오류 eventId={}", notification.getEventId(), e);
        }
    }

    /** 성공하면 null, 실패하면 이유를 돌려줍니다. */
    private String post(Notification notification) {
        Merchant merchant = merchants.findById(notification.getMerchantId()).orElseThrow();
        long timestamp = Instant.now().getEpochSecond();
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(merchant.getNotifyUrl()))
                    .timeout(TIMEOUT)
                    .header("Content-Type", "application/json")
                    .header("X-Timestamp", String.valueOf(timestamp))
                    .header("X-Signature", Signatures.sign(merchant.getNotifySecret(), timestamp, notification.getPayload()))
                    .POST(HttpRequest.BodyPublishers.ofString(notification.getPayload()))
                    .build();
            int status = http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            return status >= 200 && status < 300 ? null : "HTTP " + status;
        } catch (IOException | IllegalArgumentException e) {
            return e.getClass().getSimpleName();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "Interrupted";
        }
    }

    private void recordFailure(Notification notification, String error) {
        int attempts = notification.getAttempts() + 1;
        boolean giveUp = attempts > RETRY_DELAYS.size();
        Instant now = Instant.now();
        notifications.markFailure(notification.getId(),
                giveUp ? NotificationStatus.FAILED : NotificationStatus.PENDING,
                giveUp ? now : now.plus(RETRY_DELAYS.get(attempts - 1)),
                error);
        log.warn("통보 실패 eventId={} attempts={} error={}", notification.getEventId(), attempts, error);
    }
}
