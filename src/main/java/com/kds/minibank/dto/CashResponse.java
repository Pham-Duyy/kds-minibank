package com.kds.minibank.dto;

import com.kds.minibank.entity.AccountEntry;
import com.kds.minibank.entity.AccountTransaction;
import com.kds.minibank.entity.TransactionType;
import java.time.Instant;

public record CashResponse(
        long transactionId,
        long accountId,
        TransactionType type,
        long amount,
        long balanceAfter,
        Instant createdAt) {

    public static CashResponse of(AccountTransaction transaction, AccountEntry entry) {
        return new CashResponse(transaction.getId(), entry.getAccountId(), transaction.getType(),
                transaction.getAmount(), entry.getBalanceAfter(), transaction.getCreatedAt());
    }
}
