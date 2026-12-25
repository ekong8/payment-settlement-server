package io.github.ekong8.payment.payment;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PayRequest(
        @Schema(description = "가맹점 주문번호", example = "ORDER-0001")
        @NotBlank @Size(max = 50) String orderNo,

        @Schema(description = "상품명", example = "불고기 밀키트")
        @NotBlank @Size(max = 100) String productName,

        @Schema(description = "결제 금액(원)", example = "15000")
        @NotNull @Min(100) @Max(10_000_000) Long amount,

        @Schema(description = "모의 카드. 실제 카드번호는 받지 않습니다.", example = "SUCCESS")
        @NotNull TestCard card) {
}
