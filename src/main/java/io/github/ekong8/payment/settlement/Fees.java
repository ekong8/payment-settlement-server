package io.github.ekong8.payment.settlement;

/** 수수료와 부가세 계산. 1원 미만은 버립니다. */
public record Fees(long fee, long vat) {

    private static final long BP_BASE = 10_000;

    public static Fees of(long amount, int feeRateBp) {
        long fee = amount * feeRateBp / BP_BASE;
        return new Fees(fee, fee / 10);
    }

    /**
     * 취소할 때 돌려줄 수수료(음수).
     * 취소 금액에 수수료율을 곱하지 않고 "취소 후 수수료 - 취소 전 수수료"로 구합니다.
     * 그래야 여러 번 나눠 취소해도 버린 1원이 쌓이지 않고, 전액 취소하면 정확히 0원이 됩니다.
     */
    public static Fees refund(long remainingBefore, long remainingAfter, int feeRateBp) {
        Fees before = of(remainingBefore, feeRateBp);
        Fees after = of(remainingAfter, feeRateBp);
        return new Fees(after.fee - before.fee, after.vat - before.vat);
    }
}
