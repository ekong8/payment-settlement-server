package io.github.ekong8.payment.payment;

import io.github.ekong8.payment.merchant.ApiKeyInterceptor;
import io.github.ekong8.payment.merchant.Merchant;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.data.domain.Slice;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "결제")
@RestController
@RequestMapping("/v1/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @Operation(summary = "결제 승인", description = "승인되면 200, 카드가 거절되면 402를 응답합니다.")
    @PostMapping
    ResponseEntity<PaymentResponse> pay(
            @Parameter(hidden = true) @RequestAttribute(ApiKeyInterceptor.MERCHANT) Merchant merchant,
            @Valid @RequestBody PayRequest request) {
        Payment payment = paymentService.pay(merchant, request);
        HttpStatus status = payment.getStatus() == PaymentStatus.DECLINED ? HttpStatus.PAYMENT_REQUIRED : HttpStatus.OK;
        return ResponseEntity.status(status).body(PaymentResponse.from(payment));
    }

    @Operation(summary = "결제 목록", description = "최근 결제부터 20건씩 조회합니다. page는 0부터 시작합니다.")
    @GetMapping
    PaymentList list(
            @Parameter(hidden = true) @RequestAttribute(ApiKeyInterceptor.MERCHANT) Merchant merchant,
            @RequestParam(defaultValue = "0") int page) {
        Slice<Payment> payments = paymentService.list(merchant.getId(), Math.max(page, 0));
        return new PaymentList(payments.map(PaymentResponse::from).getContent(), payments.hasNext());
    }

    @Operation(summary = "결제 조회")
    @GetMapping("/{tid}")
    PaymentResponse get(
            @Parameter(hidden = true) @RequestAttribute(ApiKeyInterceptor.MERCHANT) Merchant merchant,
            @PathVariable String tid) {
        return PaymentResponse.from(paymentService.get(merchant.getId(), tid));
    }

    @Operation(summary = "결제 취소", description = "금액을 나눠 여러 번 취소할 수 있습니다.")
    @PostMapping("/{tid}/cancels")
    PaymentResponse cancel(
            @Parameter(hidden = true) @RequestAttribute(ApiKeyInterceptor.MERCHANT) Merchant merchant,
            @PathVariable String tid,
            @Valid @RequestBody CancelRequest request) {
        return PaymentResponse.from(paymentService.cancel(merchant.getId(), tid, request));
    }

    record PaymentList(List<PaymentResponse> payments, boolean hasNext) {
    }
}
