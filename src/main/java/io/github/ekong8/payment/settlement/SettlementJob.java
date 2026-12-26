package io.github.ekong8.payment.settlement;

import java.time.LocalDate;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 어제까지의 거래 중 아직 정산하지 않은 것을 모아 정산합니다. */
@Component
public class SettlementJob {

    private static final Logger log = LoggerFactory.getLogger(SettlementJob.class);

    private final SettlementEntryRepository entries;
    private final SettlementCreator creator;

    public SettlementJob(SettlementEntryRepository entries, SettlementCreator creator) {
        this.entries = entries;
        this.creator = creator;
    }

    /**
     * 서버가 켜질 때 한 번, 그 뒤로 매시 10분에 확인합니다. 이미 만든 정산은 건너뛰므로 여러 번 실행돼도 괜찮습니다.
     * 무료 서버는 접속이 없으면 꺼지므로, 켜질 때 확인하지 않으면 정산이 계속 밀릴 수 있습니다.
     */
    @Scheduled(initialDelay = 3, timeUnit = TimeUnit.SECONDS)
    @Scheduled(cron = "0 10 * * * *", zone = BusinessDays.ZONE_ID)
    void run() {
        settleUntil(BusinessDays.today().minusDays(1));
    }

    public void settleUntil(LocalDate lastDate) {
        for (var target : entries.findTargets(lastDate)) {
            try {
                creator.create(target.merchantId(), target.baseDate());
            } catch (RuntimeException e) {
                // 한 가맹점에서 문제가 생겨도 나머지는 계속 정산합니다. 실패한 정산은 다음 실행 때 다시 시도합니다.
                log.error("정산 실패 merchantId={} baseDate={}", target.merchantId(), target.baseDate(), e);
            }
        }
    }
}
