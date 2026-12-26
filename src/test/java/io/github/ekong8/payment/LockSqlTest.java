package io.github.ekong8.payment;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ekong8.payment.merchant.MerchantRepository;
import io.github.ekong8.payment.payment.PaymentRepository;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = {
        "app.scheduling=false",
        "spring.jpa.properties.hibernate.session_factory.statement_inspector="
                + "io.github.ekong8.payment.LockSqlTest$Recorder"})
class LockSqlTest {

    static final List<String> SQL = new CopyOnWriteArrayList<>();

    public static class Recorder implements StatementInspector {
        @Override
        public String inspect(String sql) {
            SQL.add(sql.toLowerCase());
            return sql;
        }
    }

    @Autowired PaymentRepository payments;
    @Autowired MerchantRepository merchants;

    @Test
    @Transactional
    @DisplayName("행을 잠그는 SQL은 TiDB도 이해하는 for update로 끝난다")
    void plainForUpdate() {
        SQL.clear();
        payments.findByOrderNoForUpdate(0L, "none");
        payments.findByTidForUpdate(0L, "none");
        merchants.findByIdForUpdate(0L);

        assertThat(SQL).hasSize(3).allMatch(sql -> sql.endsWith("for update"));
    }
}
