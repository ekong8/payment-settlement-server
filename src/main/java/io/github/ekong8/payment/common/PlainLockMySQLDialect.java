package io.github.ekong8.payment.common;

import org.hibernate.dialect.MySQLDialect;
import org.hibernate.dialect.RowLockStrategy;
import org.hibernate.engine.jdbc.dialect.spi.DialectResolutionInfo;

/**
 * 행을 잠글 때 "for update of 별칭" 대신 "for update"만 씁니다.
 * TiDB는 별칭을 테이블 이름으로 읽어 오류를 냅니다. "for update"는 MySQL과 TiDB가 모두 이해합니다.
 */
public class PlainLockMySQLDialect extends MySQLDialect {

    public PlainLockMySQLDialect() {
    }

    public PlainLockMySQLDialect(DialectResolutionInfo info) {
        super(info);
    }

    @Override
    public RowLockStrategy getWriteRowLockStrategy() {
        return RowLockStrategy.NONE;
    }

    @Override
    public RowLockStrategy getReadRowLockStrategy() {
        return RowLockStrategy.NONE;
    }
}
