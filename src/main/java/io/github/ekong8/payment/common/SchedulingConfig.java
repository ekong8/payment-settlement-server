package io.github.ekong8.payment.common;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 통보 전송과 정산을 정해진 시간에 자동으로 실행합니다. 테스트에서는 꺼 두고 직접 실행합니다. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.scheduling", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
