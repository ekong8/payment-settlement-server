package io.github.ekong8.payment.settlement;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

public record SettlementResponse(
        @Schema(description = "거래일") LocalDate baseDate,
        @Schema(description = "지급 예정일. 지급할 금액이 없으면 null") LocalDate payDate,
        @Schema(description = "결제 금액 합계") long salesAmount,
        @Schema(description = "취소 금액 합계") long cancelAmount,
        @Schema(description = "수수료") long fee,
        @Schema(description = "수수료의 부가세") long vat,
        @Schema(description = "앞 정산에서 넘어온 금액") long carriedAmount,
        @Schema(description = "지급할 금액") long payoutAmount,
        @Schema(description = "다음 정산으로 넘길 금액") long amountToCarry) {

    static SettlementResponse from(Settlement s) {
        return new SettlementResponse(s.getBaseDate(), s.payoutAmount() > 0 ? s.getPayDate() : null,
                s.getSalesAmount(), s.getCancelAmount(), s.getFee(), s.getVat(), s.getCarriedAmount(),
                s.payoutAmount(), s.amountToCarry());
    }
}
