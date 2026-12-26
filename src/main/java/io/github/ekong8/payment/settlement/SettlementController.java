package io.github.ekong8.payment.settlement;

import io.github.ekong8.payment.merchant.ApiKeyInterceptor;
import io.github.ekong8.payment.merchant.Merchant;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "정산")
@RestController
public class SettlementController {

    private final SettlementRepository settlements;
    private final SettlementCreator creator;

    public SettlementController(SettlementRepository settlements, SettlementCreator creator) {
        this.settlements = settlements;
        this.creator = creator;
    }

    @Operation(summary = "정산 예정 금액", description = "아직 정산하지 않은 거래를 지금 정산하면 얼마인지 계산합니다.")
    @GetMapping("/v1/settlements/upcoming")
    SettlementResponse upcoming(
            @Parameter(hidden = true) @RequestAttribute(ApiKeyInterceptor.MERCHANT) Merchant merchant) {
        return SettlementResponse.from(creator.preview(merchant));
    }

    @Operation(summary = "정산 내역 조회", description = "거래일 기준으로 조회합니다. 날짜는 2026-12-26 형식입니다.")
    @GetMapping("/v1/settlements")
    List<SettlementResponse> list(
            @Parameter(hidden = true) @RequestAttribute(ApiKeyInterceptor.MERCHANT) Merchant merchant,
            @RequestParam LocalDate from,
            @RequestParam LocalDate to) {
        return settlements.findByMerchantIdAndBaseDateBetweenOrderByBaseDateDesc(merchant.getId(), from, to)
                .stream().map(SettlementResponse::from).toList();
    }
}
