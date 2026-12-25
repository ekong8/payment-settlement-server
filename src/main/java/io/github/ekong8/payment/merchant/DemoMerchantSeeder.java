package io.github.ekong8.payment.merchant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** DEMO_API_KEY가 있으면 체험용 가맹점을 만들고, 통보받을 주소를 설정합니다. */
@Component
public class DemoMerchantSeeder implements ApplicationRunner {

    private static final String MID = "demo-mealkit";

    private final MerchantRepository merchants;
    private final String demoApiKey;
    private final String notifyUrl;
    private final String notifySecret;

    public DemoMerchantSeeder(MerchantRepository merchants,
            @Value("${app.demo-api-key}") String demoApiKey,
            @Value("${app.demo-notify-url}") String notifyUrl,
            @Value("${app.demo-notify-secret}") String notifySecret) {
        this.merchants = merchants;
        this.demoApiKey = demoApiKey;
        this.notifyUrl = notifyUrl;
        this.notifySecret = notifySecret;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (demoApiKey.isBlank()) {
            return;
        }
        Merchant merchant = merchants.findByMid(MID)
                .orElseGet(() -> new Merchant(MID, "K-Food 밀키트", ApiKeys.hash(demoApiKey)));
        if (!notifyUrl.isBlank() && !notifySecret.isBlank()) {
            merchant.receiveNotifications(notifyUrl, notifySecret);
        }
        merchants.save(merchant);
    }
}
