package com.kds.minibank.repository;

import com.kds.minibank.dto.TransactionHistoryItemResponse;
import com.kds.minibank.entity.AccountEntry;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AccountEntryRepository extends JpaRepository<AccountEntry, Long> {

    Optional<AccountEntry> findByTransactionIdAndAccountId(long transactionId, long accountId);

    List<AccountEntry> findByTransactionId(long transactionId);

    /** Sap xep theo id, khong theo thoi gian: nhieu but toan co the cung created_at (UC-09). */
    @Query(value = """
            SELECT new com.kds.minibank.dto.TransactionHistoryItemResponse(
                t.id, t.type, e.amount, t.description, e.balanceAfter, e.createdAt)
            FROM AccountEntry e JOIN AccountTransaction t ON t.id = e.transactionId
            WHERE e.accountId = :accountId
            ORDER BY e.id DESC
            """,
            countQuery = "SELECT COUNT(e) FROM AccountEntry e WHERE e.accountId = :accountId")
    Page<TransactionHistoryItemResponse> findHistory(long accountId, Pageable pageable);

    /** Gom start, khong gom end. */
    @Query(value = """
            SELECT new com.kds.minibank.dto.TransactionHistoryItemResponse(
                t.id, t.type, e.amount, t.description, e.balanceAfter, e.createdAt)
            FROM AccountEntry e JOIN AccountTransaction t ON t.id = e.transactionId
            WHERE e.accountId = :accountId AND e.createdAt >= :start AND e.createdAt < :end
            ORDER BY e.id DESC
            """,
            countQuery = """
            SELECT COUNT(e) FROM AccountEntry e
            WHERE e.accountId = :accountId AND e.createdAt >= :start AND e.createdAt < :end
            """)
    Page<TransactionHistoryItemResponse> findHistoryBetween(
            long accountId, Instant start, Instant end, Pageable pageable);
}
