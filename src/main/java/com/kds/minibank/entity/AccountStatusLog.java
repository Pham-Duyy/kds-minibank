package com.kds.minibank.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

/** Nhat ky mot lan doi trang thai tai khoan (BR-13). Khong bao gio bi sua hay xoa. */
@Entity
@Immutable
@Table(name = "account_status_log")
public class AccountStatusLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private long accountId;

    @Enumerated(EnumType.STRING)
    @Column(length = 10, nullable = false)
    private AccountStatus oldStatus;

    @Enumerated(EnumType.STRING)
    @Column(length = 10, nullable = false)
    private AccountStatus newStatus;

    @Column(nullable = false)
    private String reason;

    @Column(nullable = false)
    private long changedBy;

    @Column(nullable = false)
    private Instant changedAt;

    protected AccountStatusLog() {
        // JPA
    }

    public AccountStatusLog(long accountId, AccountStatus oldStatus, AccountStatus newStatus,
            String reason, long changedBy, Instant changedAt) {
        this.accountId = accountId;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.reason = reason;
        this.changedBy = changedBy;
        this.changedAt = changedAt;
    }

    public Long getId() {
        return id;
    }

    public long getAccountId() {
        return accountId;
    }

    public AccountStatus getOldStatus() {
        return oldStatus;
    }

    public AccountStatus getNewStatus() {
        return newStatus;
    }

    public String getReason() {
        return reason;
    }

    public long getChangedBy() {
        return changedBy;
    }

    public Instant getChangedAt() {
        return changedAt;
    }
}
