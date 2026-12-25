package io.github.ekong8.payment.payment;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CancelRequest(
        @Schema(description = "가맹점이 정하는 취소 번호. 같은 번호는 한 번만 처리됩니다.", example = "CANCEL-0001")
        @NotBlank @Size(max = 50) String cancelId,

        @Schema(description = "취소 금액(원)", example = "5000")
        @NotNull @Min(1) Long amount,

        @Schema(description = "취소 사유", example = "고객 요청")
        @NotBlank @Size(max = 100) String reason) {
}
