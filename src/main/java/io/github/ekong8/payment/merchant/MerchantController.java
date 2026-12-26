package io.github.ekong8.payment.merchant;

import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "가맹점")
@RestController
public class MerchantController {

    private final String demoApiKey;

    public MerchantController(@Value("${app.demo-api-key}") String demoApiKey) {
        this.demoApiKey = demoApiKey;
    }

    @Operation(summary = "내 가맹점 정보")
    @GetMapping("/v1/me")
    MerchantResponse me(@Parameter(hidden = true) @RequestAttribute(ApiKeyInterceptor.MERCHANT) Merchant merchant) {
        return new MerchantResponse(merchant.getMid(), merchant.getName(), merchant.getFeeRateBp(),
                merchant.getSettleDays(), merchant.receivesNotifications());
    }

    /** 관리 화면의 "체험용으로 들어가기"에 씁니다. 누구나 볼 수 있는 키이므로 체험용 가맹점에만 사용합니다. */
    @Hidden
    @GetMapping("/demo")
    DemoResponse demo() {
        return new DemoResponse(demoApiKey);
    }

    record MerchantResponse(String mid, String name, int feeRateBp, int settleDays, boolean receivesNotifications) {
    }

    record DemoResponse(String apiKey) {
    }
}
