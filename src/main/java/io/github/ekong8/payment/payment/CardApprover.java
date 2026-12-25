package io.github.ekong8.payment.payment;

/** 카드사 승인 요청. 지금은 모의 구현만 있고, 실제 카드사 연동으로 바꿔 끼울 수 있습니다. */
public interface CardApprover {

    Result approve(TestCard card, long amount);

    record Result(boolean approved, String approveNo, String declineReason) {

        static Result approved(String approveNo) {
            return new Result(true, approveNo, null);
        }

        static Result declined(String reason) {
            return new Result(false, null, reason);
        }
    }
}
