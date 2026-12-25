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

    protected Merchant() {
    }

    public Merchant(String mid, String name, String apiKeyHash) {
        this.mid = mid;
        this.name = name;
        this.apiKeyHash = apiKeyHash;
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
