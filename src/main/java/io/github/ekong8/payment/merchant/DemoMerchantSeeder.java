package io.github.ekong8.payment.merchant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** DEMO_API_KEY가 있으면 체험용 가맹점을 하나 만듭니다. */
@Component
public class DemoMerchantSeeder implements ApplicationRunner {

    private static final String MID = "demo-mealkit";

    private final MerchantRepository merchants;
    private final String demoApiKey;

    public DemoMerchantSeeder(MerchantRepository merchants, @Value("${app.demo-api-key}") String demoApiKey) {
        this.merchants = merchants;
        this.demoApiKey = demoApiKey;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!demoApiKey.isBlank() && !merchants.existsByMid(MID)) {
            merchants.save(new Merchant(MID, "K-Food 밀키트", ApiKeys.hash(demoApiKey)));
        }
    }
}
