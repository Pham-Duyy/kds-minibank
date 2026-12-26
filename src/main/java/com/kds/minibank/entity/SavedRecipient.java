package com.kds.minibank.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Mot nguoi nhan trong danh ba cua khach (UC-23). Khong phai du lieu so cai nen xoa that duoc. */
@Entity
@Table(name = "saved_recipient")
public class SavedRecipient {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Chu danh ba, khong phai chu tai khoan nhan. */
    @Column(nullable = false)
    private long customerId;

    @Column(nullable = false)
    private long accountId;

    @Column(length = 50, nullable = false)
    private String nickname;

    @Column(nullable = false)
    private Instant createdAt;

    protected SavedRecipient() {
        // JPA
    }

    public SavedRecipient(long customerId, long accountId, String nickname, Instant createdAt) {
        this.customerId = customerId;
        this.accountId = accountId;
        this.nickname = nickname;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public long getCustomerId() {
        return customerId;
    }

    public long getAccountId() {
        return accountId;
    }

    public String getNickname() {
        return nickname;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
