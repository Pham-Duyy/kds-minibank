package com.kds.minibank.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Tai khoan thanh toan. Tien: long, don vi VND.
 * DynamicUpdate: doi trang thai chi ghi cot status va version, khong ghi lai so du (SRS muc 5.6).
 */
@Entity
@DynamicUpdate
@Table(name = "account")
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 10, nullable = false, updatable = false)
    private String accountNumber;

    @Column(nullable = false, updatable = false)
    private long customerId;

    @Column(nullable = false)
    private long balance;

    @Enumerated(EnumType.STRING)
    @Column(length = 10, nullable = false)
    private AccountStatus status;

    /** Lop bao ve thu hai chong lost update (BR-16). */
    @Version
    private Long version;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected Account() {
        // JPA
    }

    /** id = null khi tao moi, database se tu sinh. */
    public Account(Long id, String accountNumber, long customerId, long balance,
            AccountStatus status, Instant createdAt) {
        this.id = id;
        this.accountNumber = accountNumber;
        this.customerId = customerId;
        this.balance = balance;
        this.status = status;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public long getCustomerId() {
        return customerId;
    }

    public long getBalance() {
        return balance;
    }

    /** Chi LedgerWriter duoc goi, de moi thay doi so du deu co but toan (BR-06). Tra ve so du moi. */
    public long changeBalance(long delta) {
        balance = Math.addExact(balance, delta);
        return balance;
    }

    public AccountStatus getStatus() {
        return status;
    }

    /** Chi AccountStatusService duoc goi, de moi lan doi trang thai deu co nhat ky (BR-13). */
    public void changeStatus(AccountStatus newStatus) {
        status = newStatus;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
