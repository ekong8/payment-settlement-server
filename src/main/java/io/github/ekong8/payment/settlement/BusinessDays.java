package io.github.ekong8.payment.settlement;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;

/** 정산에 쓰는 날짜 계산. 날짜는 항상 한국 시간 기준입니다. */
public final class BusinessDays {

    public static final String ZONE_ID = "Asia/Seoul";
    private static final ZoneId ZONE = ZoneId.of(ZONE_ID);

    private BusinessDays() {
    }

    public static LocalDate today() {
        return LocalDate.now(ZONE);
    }

    /** 주말을 빼고 days일 뒤의 날짜. 공휴일은 아직 반영하지 않습니다. */
    public static LocalDate plus(LocalDate date, int days) {
        LocalDate result = date;
        int left = days;
        while (left > 0) {
            result = result.plusDays(1);
            if (result.getDayOfWeek() != DayOfWeek.SATURDAY && result.getDayOfWeek() != DayOfWeek.SUNDAY) {
                left--;
            }
        }
        return result;
    }
}
