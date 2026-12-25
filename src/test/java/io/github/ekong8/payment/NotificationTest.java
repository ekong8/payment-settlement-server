package io.github.ekong8.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import io.github.ekong8.payment.merchant.ApiKeys;
import io.github.ekong8.payment.merchant.Merchant;
import io.github.ekong8.payment.merchant.MerchantRepository;
import io.github.ekong8.payment.notification.NotificationSender;
import io.github.ekong8.payment.notification.Signatures;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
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

/** 가맹점 역할의 작은 서버를 띄워 통보가 실제로 도착하는지 확인합니다. */
@SpringBootTest(properties = "app.notification-scheduler=false")
@AutoConfigureMockMvc
class NotificationTest {

    static final String SECRET = "notify-secret";

    @Autowired MockMvc mvc;
    @Autowired MerchantRepository merchants;
    @Autowired NotificationSender sender;
    @Autowired JdbcTemplate jdbc;

    record Received(String timestamp, String signature, String body) {
    }

    HttpServer shop;
    final List<Received> received = new CopyOnWriteArrayList<>();
    volatile int shopStatus = 200;
    String apiKey;

    @BeforeEach
    void openShop() throws Exception {
        jdbc.update("DELETE FROM notifications");
        shop = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        shop.setExecutor(Executors.newCachedThreadPool());
        shop.createContext("/notify", exchange -> {
            received.add(new Received(
                    exchange.getRequestHeaders().getFirst("X-Timestamp"),
                    exchange.getRequestHeaders().getFirst("X-Signature"),
                    new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            exchange.sendResponseHeaders(shopStatus, -1);
            exchange.close();
        });
        shop.start();
        apiKey = newMerchant();
    }

    @AfterEach
    void closeShop() {
        shop.stop(0);
    }

    @Test
    @DisplayName("결제하면 서명된 통보가 가맹점에 도착한다")
    void approved() throws Exception {
        String tid = pay("ORDER-1");
        sender.sendDue();

        assertThat(received).hasSize(1);
        Received notice = received.getFirst();
        assertThat(notice.signature())
                .isEqualTo(Signatures.sign(SECRET, Long.parseLong(notice.timestamp()), notice.body()));
        assertThat((String) JsonPath.read(notice.body(), "$.type")).isEqualTo("PAYMENT_APPROVED");
        assertThat((String) JsonPath.read(notice.body(), "$.tid")).isEqualTo(tid);
        assertThat((Integer) JsonPath.read(notice.body(), "$.amount")).isEqualTo(15000);
        list(tid).andExpect(jsonPath("$[0].status").value("SENT")).andExpect(jsonPath("$[0].attempts").value(1));

        sender.sendDue();
        assertThat(received).hasSize(1);
    }

    @Test
    @DisplayName("부분 취소하면 남은 금액이 담긴 통보를 보내고, 실패한 취소는 통보하지 않는다")
    void canceled() throws Exception {
        String tid = pay("ORDER-1");
        cancel(tid, "C-1", 5000).andExpect(status().isOk());
        cancel(tid, "C-1", 5000).andExpect(status().isOk());
        cancel(tid, "C-2", 99999).andExpect(status().isConflict());
        sender.sendDue();

        assertThat(received).hasSize(2);
        String body = received.stream().map(Received::body).filter(b -> b.contains("PAYMENT_CANCELED"))
                .findFirst().orElseThrow();
        assertThat((Integer) JsonPath.read(body, "$.remainingAmount")).isEqualTo(10000);
    }

    @Test
    @DisplayName("같은 주문을 다시 요청해도 통보는 한 번만 만든다")
    void sameOrderTwice() throws Exception {
        pay("ORDER-1");
        String tid = pay("ORDER-1");
        list(tid).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    @DisplayName("가맹점 서버가 오류를 내도 결제는 유지되고, 1분 뒤에 같은 내용으로 다시 보낸다")
    void retry() throws Exception {
        shopStatus = 500;
        String tid = pay("ORDER-1");
        sender.sendDue();
        list(tid).andExpect(jsonPath("$[0].status").value("PENDING"))
                .andExpect(jsonPath("$[0].lastError").value("HTTP 500"));

        shopStatus = 200;
        sender.sendDue(); // 아직 1분이 지나지 않아 보내지 않습니다.
        assertThat(received).hasSize(1);

        passTime();
        sender.sendDue();
        assertThat(received).hasSize(2);
        assertThat(received.get(1).body()).isEqualTo(received.get(0).body());
        list(tid).andExpect(jsonPath("$[0].status").value("SENT")).andExpect(jsonPath("$[0].attempts").value(2));
    }

    @Test
    @DisplayName("가맹점 서버가 꺼져 있으면 5번까지만 보내고, 나중에 직접 다시 보낼 수 있다")
    void giveUpThenResend() throws Exception {
        shopStatus = 503;
        String tid = pay("ORDER-1");
        for (int i = 0; i < 7; i++) {
            sender.sendDue();
            passTime();
        }
        assertThat(received).hasSize(5);
        String response = list(tid).andExpect(jsonPath("$[0].status").value("FAILED"))
                .andReturn().getResponse().getContentAsString();
        String eventId = JsonPath.read(response, "$[0].eventId");

        resend(newMerchant(), eventId).andExpect(status().isConflict()); // 다른 가맹점
        shopStatus = 200;
        resend(apiKey, eventId).andExpect(status().isAccepted());
        sender.sendDue();
        assertThat(received).hasSize(6);
        list(tid).andExpect(jsonPath("$[0].status").value("SENT"));
    }

    @Test
    @DisplayName("연결할 수 없는 주소여도 오류를 기록하고 다시 보낼 준비를 한다")
    void unreachable() throws Exception {
        String tid = pay("ORDER-1");
        shop.stop(0);
        sender.sendDue();
        list(tid).andExpect(jsonPath("$[0].status").value("PENDING"))
                .andExpect(jsonPath("$[0].lastError").value("ConnectException"));
    }

    @Test
    @DisplayName("서버 여러 대가 동시에 보내도 통보는 한 번씩만 나간다")
    void manySenders() throws Exception {
        for (int i = 0; i < 10; i++) {
            pay("ORDER-" + i);
        }
        try (var executor = Executors.newFixedThreadPool(4)) {
            for (int i = 0; i < 4; i++) {
                executor.submit(sender::sendDue);
            }
        }
        assertThat(received).hasSize(10);
        assertThat(received.stream().map(Received::body).distinct()).hasSize(10);
    }

    /** 다시 보낼 시간이 된 것처럼 만듭니다. */
    private void passTime() {
        jdbc.update("UPDATE notifications SET next_attempt_at = '2020-01-01' WHERE status = 'PENDING'");
    }

    private String newMerchant() {
        String key = "test_" + UUID.randomUUID();
        Merchant merchant = new Merchant("m" + UUID.randomUUID().toString().substring(0, 20), "테스트 상점",
                ApiKeys.hash(key));
        merchant.receiveNotifications("http://127.0.0.1:" + shop.getAddress().getPort() + "/notify", SECRET);
        merchants.save(merchant);
        return key;
    }

    private String pay(String orderNo) throws Exception {
        return JsonPath.read(mvc.perform(post("/v1/payments").header("X-API-KEY", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderNo": "%s", "productName": "불고기 밀키트", "amount": 15000, "card": "SUCCESS"}
                                """.formatted(orderNo)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.tid");
    }

    private ResultActions cancel(String tid, String cancelId, long amount) throws Exception {
        return mvc.perform(post("/v1/payments/" + tid + "/cancels").header("X-API-KEY", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"cancelId": "%s", "amount": %d, "reason": "고객 요청"}
                        """.formatted(cancelId, amount)));
    }

    private ResultActions list(String tid) throws Exception {
        return mvc.perform(get("/v1/payments/" + tid + "/notifications").header("X-API-KEY", apiKey))
                .andExpect(status().isOk());
    }

    private ResultActions resend(String key, String eventId) throws Exception {
        return mvc.perform(post("/v1/notifications/" + eventId + "/resend").header("X-API-KEY", key));
    }
}
