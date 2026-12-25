package io.github.ekong8.payment.common;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "요청 값을 확인해 주세요."),
    INVALID_API_KEY(HttpStatus.UNAUTHORIZED, "API 키가 없거나 올바르지 않습니다."),
    PAYMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "결제 내역을 찾을 수 없습니다."),
    ORDER_AMOUNT_MISMATCH(HttpStatus.CONFLICT, "같은 주문번호로 다른 금액이 요청되었습니다."),
    NOT_CANCELABLE(HttpStatus.CONFLICT, "취소할 수 없는 상태의 결제입니다."),
    CANCEL_AMOUNT_EXCEEDED(HttpStatus.CONFLICT, "취소할 수 있는 금액보다 큽니다."),
    CANCEL_ID_REUSED(HttpStatus.CONFLICT, "같은 취소 번호로 다른 금액이 요청되었습니다."),
    NOTIFICATION_NOT_RESENDABLE(HttpStatus.CONFLICT, "다시 보낼 수 있는 통보가 없습니다.");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus status() {
        return status;
    }

    public String message() {
        return message;
    }
}
