package com.kds.minibank.repository;

import com.kds.minibank.entity.AccountTransaction;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AccountTransactionRepository extends JpaRepository<AccountTransaction, Long> {

    Optional<AccountTransaction> findByCreatedByAndIdempotencyKey(long createdBy, String idempotencyKey);

    /** Tong tien da chuyen di tu tai khoan, khong tinh tien rut (BR-07). Gom start, khong gom end. */
    @Query("""
            SELECT COALESCE(SUM(t.amount), 0L) FROM AccountTransaction t
            WHERE t.fromAccountId = :accountId AND t.type = com.kds.minibank.entity.TransactionType.TRANSFER
              AND t.createdAt >= :start AND t.createdAt < :end
            """)
    long sumTransferred(long accountId, Instant start, Instant end);
}
