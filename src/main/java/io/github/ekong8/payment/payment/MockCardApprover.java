package io.github.ekong8.payment.payment;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

@Component
public class MockCardApprover implements CardApprover {

    private final SecureRandom random = new SecureRandom();

    @Override
    public Result approve(TestCard card, long amount) {
        return switch (card) {
            case SUCCESS -> Result.approved("%08d".formatted(random.nextInt(100_000_000)));
            case LIMIT_EXCEEDED -> Result.declined("카드 한도를 초과했습니다.");
            case EXPIRED -> Result.declined("유효기간이 지난 카드입니다.");
        };
    }
}
