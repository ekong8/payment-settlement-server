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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntFunction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** 실제 MySQL에 연결해 API를 처음부터 끝까지 확인합니다. */
@SpringBootTest(properties = "app.scheduling=false")
@AutoConfigureMockMvc
class PaymentApiTest {

    @Autowired MockMvc mvc;
    @Autowired MerchantRepository merchants;
    @Autowired JdbcTemplate jdbc;

    String apiKey;

    @BeforeEach
    void createMerchant() {
        apiKey = newMerchant();
    }

    @Test
    @DisplayName("결제하면 승인번호를 받고, 다시 조회할 수 있다")
    void pay() throws Exception {
        String tid = tidOf(pay("ORDER-1", 15000, "SUCCESS")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.approveNo").isNotEmpty())
                .andExpect(jsonPath("$.remainingAmount").value(15000)));

        mvc.perform(get("/v1/payments/" + tid).header("X-API-KEY", apiKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderNo").value("ORDER-1"));
    }

    @Test
    @DisplayName("같은 주문을 다시 요청하면 새로 결제하지 않고 기존 결과를 준다")
    void sameOrderTwice() throws Exception {
        String first = tidOf(pay("ORDER-1", 15000, "SUCCESS"));
        String second = tidOf(pay("ORDER-1", 15000, "SUCCESS").andExpect(status().isOk()));
        assertThat(second).isEqualTo(first);

        pay("ORDER-1", 20000, "SUCCESS")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_AMOUNT_MISMATCH"));
    }

    @Test
    @DisplayName("같은 주문이 동시에 20번 들어와도 한 번만 결제된다")
    void sameOrderConcurrently() throws Exception {
        List<MockHttpServletResponse> responses =
                concurrently(20, i -> () -> pay("ORDER-1", 15000, "SUCCESS").andReturn().getResponse());

        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsOnly(200);
        List<String> approveNos = new ArrayList<>();
        for (MockHttpServletResponse response : responses) {
            approveNos.add(JsonPath.read(response.getContentAsString(), "$.approveNo"));
        }
        assertThat(approveNos).doesNotContainNull();
        assertThat(approveNos.stream().distinct()).hasSize(1);
    }

    @Test
    @DisplayName("카드가 거절되면 402를 받고, 같은 주문으로 다시 결제할 수 있다")
    void declinedThenRetry() throws Exception {
        pay("ORDER-1", 15000, "LIMIT_EXCEEDED")
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.status").value("DECLINED"))
                .andExpect(jsonPath("$.declineReason").isNotEmpty());

        pay("ORDER-1", 15000, "SUCCESS")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.declineReason").isEmpty());
    }

    @Test
    @DisplayName("금액을 나눠 취소할 수 있고, 남은 금액보다 많이 취소할 수 없다")
    void partialCancel() throws Exception {
        String tid = tidOf(pay("ORDER-1", 15000, "SUCCESS"));

        cancel(apiKey, tid, "C-1", 5000)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PARTIAL_CANCELED"))
                .andExpect(jsonPath("$.remainingAmount").value(10000));
        cancel(apiKey, tid, "C-2", 10001)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CANCEL_AMOUNT_EXCEEDED"));
        cancel(apiKey, tid, "C-3", 10000)
                .andExpect(jsonPath("$.status").value("CANCELED"));
        cancel(apiKey, tid, "C-4", 1)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NOT_CANCELABLE"));
    }

    @Test
    @DisplayName("같은 취소 번호는 한 번만 처리된다")
    void sameCancelTwice() throws Exception {
        String tid = tidOf(pay("ORDER-1", 15000, "SUCCESS"));

        cancel(apiKey, tid, "C-1", 5000);
        cancel(apiKey, tid, "C-1", 5000)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canceledAmount").value(5000));
        cancel(apiKey, tid, "C-1", 3000)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CANCEL_ID_REUSED"));
    }

    @Test
    @DisplayName("동시에 20번 취소해도 결제 금액을 넘지 않는다")
    void cancelConcurrently() throws Exception {
        String tid = tidOf(pay("ORDER-1", 10000, "SUCCESS"));

        List<MockHttpServletResponse> responses =
                concurrently(20, i -> () -> cancel(apiKey, tid, "C-" + i, 3000).andReturn().getResponse());

        assertThat(responses).filteredOn(r -> r.getStatus() == 200).hasSize(3);
        assertThat(responses).filteredOn(r -> r.getStatus() == 409).hasSize(17);
        Long canceled = jdbc.queryForObject("""
                SELECT SUM(c.amount) FROM payment_cancels c JOIN payments p ON p.id = c.payment_id WHERE p.tid = ?
                """, Long.class, tid);
        assertThat(canceled).isEqualTo(9000);
    }

    @Test
    @DisplayName("거절된 결제는 취소할 수 없다")
    void cancelDeclined() throws Exception {
        String tid = tidOf(pay("ORDER-1", 15000, "EXPIRED"));
        cancel(apiKey, tid, "C-1", 15000)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NOT_CANCELABLE"));
    }

    @Test
    @DisplayName("API 키가 없거나 틀리면 401을 받는다")
    void invalidApiKey() throws Exception {
        mvc.perform(get("/v1/payments/T1")).andExpect(status().isUnauthorized());
        mvc.perform(get("/v1/payments/T1").header("X-API-KEY", "wrong")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("다른 가맹점의 결제는 조회하거나 취소할 수 없다")
    void otherMerchant() throws Exception {
        String tid = tidOf(pay("ORDER-1", 15000, "SUCCESS"));
        String otherKey = newMerchant();

        mvc.perform(get("/v1/payments/" + tid).header("X-API-KEY", otherKey)).andExpect(status().isNotFound());
        cancel(otherKey, tid, "C-1", 15000).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("내 결제만 최근 것부터 20건씩 조회한다")
    void list() throws Exception {
        for (int i = 1; i <= 21; i++) {
            pay("ORDER-" + i, 15000, "SUCCESS");
        }
        mvc.perform(get("/v1/payments").header("X-API-KEY", apiKey))
                .andExpect(jsonPath("$.payments.length()").value(20))
                .andExpect(jsonPath("$.payments[0].orderNo").value("ORDER-21"))
                .andExpect(jsonPath("$.hasNext").value(true));
        mvc.perform(get("/v1/payments").param("page", "1").header("X-API-KEY", apiKey))
                .andExpect(jsonPath("$.payments.length()").value(1))
                .andExpect(jsonPath("$.hasNext").value(false));
        mvc.perform(get("/v1/payments").header("X-API-KEY", newMerchant()))
                .andExpect(jsonPath("$.payments.length()").value(0));
    }

    @Test
    @DisplayName("잘못된 금액과 모르는 카드는 400을 받는다")
    void invalidRequest() throws Exception {
        String tid = tidOf(pay("ORDER-0", 15000, "SUCCESS"));

        pay("ORDER-1", -1000, "SUCCESS").andExpect(status().isBadRequest());
        pay("", 15000, "SUCCESS").andExpect(status().isBadRequest());
        pay("ORDER-1", 15000, "UNKNOWN").andExpect(status().isBadRequest());
        cancel(apiKey, tid, "C-1", 0).andExpect(status().isBadRequest());
    }

    private String newMerchant() {
        String key = "test_" + UUID.randomUUID();
        merchants.save(new Merchant("m" + UUID.randomUUID().toString().substring(0, 20), "테스트 상점", ApiKeys.hash(key)));
        return key;
    }

    private ResultActions pay(String orderNo, long amount, String card) throws Exception {
        return mvc.perform(post("/v1/payments").header("X-API-KEY", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"orderNo": "%s", "productName": "불고기 밀키트", "amount": %d, "card": "%s"}
                        """.formatted(orderNo, amount, card)));
    }

    private ResultActions cancel(String key, String tid, String cancelId, long amount) throws Exception {
        return mvc.perform(post("/v1/payments/" + tid + "/cancels").header("X-API-KEY", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"cancelId": "%s", "amount": %d, "reason": "고객 요청"}
                        """.formatted(cancelId, amount)));
    }

    private static String tidOf(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.tid");
    }

    private static <T> List<T> concurrently(int count, IntFunction<Callable<T>> task) throws Exception {
        List<Callable<T>> tasks = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            tasks.add(task.apply(i));
        }
        try (var executor = Executors.newFixedThreadPool(count)) {
            List<T> results = new ArrayList<>();
            for (Future<T> future : executor.invokeAll(tasks)) {
                results.add(future.get());
            }
            return results;
        }
    }
}
