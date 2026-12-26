package com.kds.minibank.repository;

import com.kds.minibank.dto.AccountStatusLogResponse;
import com.kds.minibank.entity.AccountStatusLog;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AccountStatusLogRepository extends JpaRepository<AccountStatusLog, Long> {

    /** Moi nhat truoc, xep theo id vi nhieu dong co the cung changed_at (UC-21). */
    @Query(value = """
            SELECT new com.kds.minibank.dto.AccountStatusLogResponse(l.id, l.changedAt, a.id, a.accountNumber,
                c.fullName, l.oldStatus, l.newStatus, l.reason, u.username)
            FROM AccountStatusLog l JOIN Account a ON a.id = l.accountId
                JOIN Customer c ON c.id = a.customerId JOIN AppUser u ON u.id = l.changedBy
            ORDER BY l.id DESC
            """,
            countQuery = "SELECT COUNT(l) FROM AccountStatusLog l")
    Page<AccountStatusLogResponse> findLogs(Pageable pageable);

    /** Gom start, khong gom end. */
    @Query(value = """
            SELECT new com.kds.minibank.dto.AccountStatusLogResponse(l.id, l.changedAt, a.id, a.accountNumber,
                c.fullName, l.oldStatus, l.newStatus, l.reason, u.username)
            FROM AccountStatusLog l JOIN Account a ON a.id = l.accountId
                JOIN Customer c ON c.id = a.customerId JOIN AppUser u ON u.id = l.changedBy
            WHERE l.changedAt >= :start AND l.changedAt < :end
            ORDER BY l.id DESC
            """,
            countQuery = "SELECT COUNT(l) FROM AccountStatusLog l WHERE l.changedAt >= :start AND l.changedAt < :end")
    Page<AccountStatusLogResponse> findLogsBetween(Instant start, Instant end, Pageable pageable);
}
