package io.github.ekong8.payment.merchant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 가맹점. 결제 서버를 이용하는 쇼핑몰입니다. */
@Entity
@Table(name = "merchants")
public class Merchant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String mid;

    private String name;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 64)
    private String apiKeyHash;

    /** 결제통보를 받을 주소. 없으면 통보하지 않습니다. */
    private String notifyUrl;

    /** 통보 서명에 쓰는 비밀키. 서명할 때 원문이 필요해 해시로 저장할 수 없습니다. */
    private String notifySecret;

    /** 수수료율. 1bp = 0.01%이고, 300이면 3%입니다. */
    private int feeRateBp = 300;

    /** 거래일에서 며칠(영업일) 뒤에 지급하는지 */
    private int settleDays = 3;

    protected Merchant() {
    }

    public Merchant(String mid, String name, String apiKeyHash) {
        this.mid = mid;
        this.name = name;
        this.apiKeyHash = apiKeyHash;
    }

    public void receiveNotifications(String url, String secret) {
        this.notifyUrl = url;
        this.notifySecret = secret;
    }

    public boolean receivesNotifications() {
        return notifyUrl != null;
    }

    public String getNotifyUrl() {
        return notifyUrl;
    }

    public String getNotifySecret() {
        return notifySecret;
    }

    public void changeTerms(int feeRateBp, int settleDays) {
        this.feeRateBp = feeRateBp;
        this.settleDays = settleDays;
    }

    public int getFeeRateBp() {
        return feeRateBp;
    }

    public int getSettleDays() {
        return settleDays;
    }

    public Long getId() {
        return id;
    }

    public String getMid() {
        return mid;
    }

    public String getName() {
        return name;
    }
}
