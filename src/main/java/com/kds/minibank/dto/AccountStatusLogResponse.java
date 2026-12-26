package com.kds.minibank.dto;

import com.kds.minibank.entity.AccountStatus;
import java.time.Instant;

/** UC-21. changedBy la ten dang nhap cua nguoi thuc hien. */
public record AccountStatusLogResponse(long id, Instant changedAt, long accountId, String accountNumber,
        String customerName, AccountStatus oldStatus, AccountStatus newStatus, String reason, String changedBy) {
}
