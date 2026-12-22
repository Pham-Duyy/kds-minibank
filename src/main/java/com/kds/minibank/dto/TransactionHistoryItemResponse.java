package com.kds.minibank.dto;

import com.kds.minibank.entity.TransactionType;
import java.time.Instant;

/** Mot dong sao ke. amount duong: tien vao, am: tien ra; balanceAfter la cua chinh tai khoan dang xem. */
public record TransactionHistoryItemResponse(
        long transactionId,
        TransactionType type,
        long amount,
        String description,
        long balanceAfter,
        Instant createdAt) {
}
