package com.kds.minibank.dto;

import com.kds.minibank.entity.Account;
import com.kds.minibank.entity.AccountStatus;
import java.time.Instant;

public record AccountResponse(
        long id,
        String accountNumber,
        long customerId,
        long balance,
        AccountStatus status,
        Instant createdAt) {

    public static AccountResponse from(Account a) {
        return new AccountResponse(a.getId(), a.getAccountNumber(), a.getCustomerId(),
                a.getBalance(), a.getStatus(), a.getCreatedAt());
    }
}
