package io.github.ekong8.payment.common;

public record ErrorResponse(String code, String message) {

    static ErrorResponse of(ErrorCode code) {
        return new ErrorResponse(code.name(), code.message());
    }
}
