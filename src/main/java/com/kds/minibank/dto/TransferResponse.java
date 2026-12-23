package com.kds.minibank.dto;

import com.kds.minibank.entity.AccountEntry;
import com.kds.minibank.entity.AccountTransaction;
import com.kds.minibank.entity.TransactionType;
import java.time.Instant;

/** balanceAfter la so du cua tai khoan NGUON; khong bao gio tra so du cua ben nhan. */
public record TransferResponse(
        long transactionId,
        TransactionType type,
        long fromAccountId,
        String toAccountNumber,
        long amount,
        long balanceAfter,
        Instant createdAt) {

    public static TransferResponse of(AccountTransaction transaction, AccountEntry sourceEntry,
            String toAccountNumber) {
        return new TransferResponse(transaction.getId(), transaction.getType(), transaction.getFromAccountId(),
                toAccountNumber, transaction.getAmount(), sourceEntry.getBalanceAfter(), transaction.getCreatedAt());
    }
}
