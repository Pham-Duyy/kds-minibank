package com.kds.minibank.dto;

import com.kds.minibank.entity.TransactionType;
import java.time.Instant;

/** amount luon duong; chieu tien the hien qua from (null khi nap) va to (null khi rut). */
public record TransactionDetailResponse(
        long transactionId,
        TransactionType type,
        long amount,
        String description,
        Side from,
        Side to,
        Instant createdAt) {

    /** Mot phia cua giao dich. balanceAfter = null khi nguoi xem la khach va tai khoan nay khong phai cua ho. */
    public record Side(String accountNumber, Long balanceAfter) {

        public Side(String accountNumber, long balanceAfter) {
            this(accountNumber, Long.valueOf(balanceAfter));
        }
    }
}
