package io.github.ekong8.payment.payment;

/** 모의 카드. 실제 카드번호는 받지도, 저장하지도 않습니다. */
public enum TestCard {
    SUCCESS,
    LIMIT_EXCEEDED,
    EXPIRED
}
