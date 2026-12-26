package io.github.ekong8.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.ekong8.payment.merchant.ApiKeys;
import io.github.ekong8.payment.merchant.Merchant;
import io.github.ekong8.payment.merchant.MerchantRepository;
import io.github.ekong8.payment.settlement.BusinessDays;
import io.github.ekong8.payment.settlement.SettlementJob;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(properties = "app.scheduling=false")
@AutoConfigureMockMvc
class SettlementTest {

    static final LocalDate MONDAY = LocalDate.of(2026, 12, 14);
    static final LocalDate TUESDAY = MONDAY.plusDays(1);
    static final LocalDate THURSDAY = MONDAY.plusDays(3);

    @Autowired MockMvc mvc;
    @Autowired MerchantRepository merchants;
    @Autowired SettlementJob job;
    @Autowired JdbcTemplate jdbc;

    Merchant merchant;
    String apiKey;

    @BeforeEach
    void createMerchant() {
        apiKey = "test_" + UUID.randomUUID();
        merchant = merchants.save(new Merchant("m" + UUID.randomUUID().toString().substring(0, 20), "테스트 상점",
                ApiKeys.hash(apiKey)));
    }

    @Test
    @DisplayName("하루 결제에서 수수료 3%와 부가세를 빼고, 주말을 제외한 3일 뒤에 지급한다")
    void settle() throws Exception {
        pay("ORDER-1", 15000, THURSDAY);
        pay("ORDER-2", 10000, THURSDAY);
        job.settleUntil(THURSDAY);

        settlement(THURSDAY)
                .andExpect(jsonPath("$[0].baseDate").value("2026-12-17"))
                .andExpect(jsonPath("$[0].payDate").value("2026-12-22")) // 목요일 + 영업일 3일 = 화요일
                .andExpect(jsonPath("$[0].salesAmount").value(25000))
                .andExpect(jsonPath("$[0].fee").value(750))
                .andExpect(jsonPath("$[0].vat").value(75))
                .andExpect(jsonPath("$[0].payoutAmount").value(24175));
    }

    @Test
    @DisplayName("오늘 거래는 아직 정산하지 않고, 한국 날짜로 저장한다")
    void todayIsNotSettled() throws Exception {
        String tid = pay("ORDER-1", 15000, null);
        job.settleUntil(BusinessDays.today().minusDays(1));

        settlement(BusinessDays.today()).andExpect(jsonPath("$.length()").value(0));
        assertThat(jdbc.queryForObject("""
                SELECT CAST(e.business_date AS CHAR) FROM settlement_entries e
                JOIN payments p ON p.id = e.payment_id WHERE p.tid = ?
                """, String.class, tid)).isEqualTo(BusinessDays.today().toString());
    }

    @Test
    @DisplayName("같은 날 여러 번 나눠 전액 취소하면 수수료도 정확히 0원이 된다")
    void refundWithoutRoundingLoss() throws Exception {
        String tid = pay("ORDER-1", 10000, MONDAY);
        cancel(tid, "C-1", 3333, MONDAY);
        cancel(tid, "C-2", 3333, MONDAY);
        cancel(tid, "C-3", 3334, MONDAY);
        job.settleUntil(MONDAY);

        settlement(MONDAY)
                .andExpect(jsonPath("$[0].salesAmount").value(10000))
                .andExpect(jsonPath("$[0].cancelAmount").value(10000))
                .andExpect(jsonPath("$[0].fee").value(0))
                .andExpect(jsonPath("$[0].vat").value(0))
                .andExpect(jsonPath("$[0].payoutAmount").value(0))
                .andExpect(jsonPath("$[0].payDate").isEmpty());
    }

    @Test
    @DisplayName("취소가 더 많은 날은 지급하지 않고, 부족한 금액을 다음 정산에서 뺀다")
    void carryOver() throws Exception {
        String tid = pay("ORDER-1", 10000, MONDAY);
        cancel(tid, "C-1", 10000, TUESDAY);
        pay("ORDER-2", 20000, THURSDAY);
        job.settleUntil(THURSDAY);

        settlement(MONDAY).andExpect(jsonPath("$[0].payoutAmount").value(9670));
        settlement(TUESDAY)
                .andExpect(jsonPath("$[0].payoutAmount").value(0))
                .andExpect(jsonPath("$[0].amountToCarry").value(-9670));
        settlement(THURSDAY)
                .andExpect(jsonPath("$[0].carriedAmount").value(-9670))
                .andExpect(jsonPath("$[0].payoutAmount").value(20000 - 600 - 60 - 9670));
    }

    @Test
    @DisplayName("수수료율이 바뀌어도 이전 결제의 취소에는 결제할 때의 수수료율을 쓴다")
    void keepFeeRateOfPayment() throws Exception {
        String tid = pay("ORDER-1", 10000, MONDAY);
        merchant.changeTerms(200, 1);
        merchants.save(merchant);
        cancel(tid, "C-1", 10000, MONDAY);
        pay("ORDER-2", 10000, TUESDAY);
        job.settleUntil(TUESDAY);

        settlement(MONDAY).andExpect(jsonPath("$[0].fee").value(0));
        settlement(TUESDAY)
                .andExpect(jsonPath("$[0].fee").value(200))
                .andExpect(jsonPath("$[0].payDate").value("2026-12-16"));
    }

    @Test
    @DisplayName("정산이 동시에 여러 번 실행돼도 하루에 한 번만 만들어진다")
    void settleConcurrently() throws Exception {
        pay("ORDER-1", 10000, MONDAY);
        try (var executor = Executors.newFixedThreadPool(5)) {
            for (int i = 0; i < 5; i++) {
                executor.submit(() -> job.settleUntil(MONDAY));
            }
        }
        job.settleUntil(MONDAY);
        settlement(MONDAY)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].salesAmount").value(10000));
    }

    @Test
    @DisplayName("정산이 끝난 뒤 늦게 저장된 거래는 빠뜨리지 않고 다음 정산에 넣는다")
    void lateEntry() throws Exception {
        pay("ORDER-1", 10000, MONDAY);
        job.settleUntil(MONDAY);
        pay("ORDER-2", 5000, MONDAY);
        pay("ORDER-3", 10000, TUESDAY);
        job.settleUntil(TUESDAY);

        settlement(MONDAY).andExpect(jsonPath("$[0].salesAmount").value(10000));
        settlement(TUESDAY).andExpect(jsonPath("$[0].salesAmount").value(15000));
    }

    @Test
    @DisplayName("정산 예정 금액은 저장하지 않고 계산만 한다")
    void upcoming() throws Exception {
        pay("ORDER-1", 10000, null);
        for (int i = 0; i < 2; i++) {
            mvc.perform(get("/v1/settlements/upcoming").header("X-API-KEY", apiKey))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.payoutAmount").value(9670));
        }
        settlement(BusinessDays.today()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("날짜 형식이 틀리면 400을 받는다")
    void invalidDate() throws Exception {
        mvc.perform(get("/v1/settlements").param("from", "12월").param("to", "2026-12-31").header("X-API-KEY", apiKey))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    /** date가 있으면 그날 있었던 결제인 것처럼 날짜를 바꿉니다. */
    private String pay(String orderNo, long amount, LocalDate date) throws Exception {
        String tid = JsonPath.read(send("/v1/payments", """
                {"orderNo": "%s", "productName": "불고기 밀키트", "amount": %d, "card": "SUCCESS"}
                """.formatted(orderNo, amount)), "$.tid");
        moveLastEntryTo(date);
        return tid;
    }

    private void cancel(String tid, String cancelId, long amount, LocalDate date) throws Exception {
        send("/v1/payments/" + tid + "/cancels", """
                {"cancelId": "%s", "amount": %d, "reason": "고객 요청"}
                """.formatted(cancelId, amount));
        moveLastEntryTo(date);
    }

    private String send(String path, String body) throws Exception {
        return mvc.perform(post(path).header("X-API-KEY", apiKey).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private void moveLastEntryTo(LocalDate date) {
        if (date != null) {
            jdbc.update("UPDATE settlement_entries SET business_date = ? WHERE merchant_id = ? ORDER BY id DESC LIMIT 1",
                    date.toString(), merchant.getId());
        }
    }

    private ResultActions settlement(LocalDate date) throws Exception {
        return mvc.perform(get("/v1/settlements").param("from", date.toString()).param("to", date.toString())
                .header("X-API-KEY", apiKey)).andExpect(status().isOk());
    }
}
