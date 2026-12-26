package com.kds.minibank.repository;

import com.kds.minibank.entity.AccountTransaction;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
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

    /** So giao dich va so tien theo ngay cua mui gio zone, moi loai mot dong (UC-20). Gom start, khong gom end. */
    @Query(nativeQuery = true, value = """
            SELECT CAST(timezone(:zone, created_at) AS date) AS "day", type AS "type",
                   COUNT(*) AS "count", CAST(SUM(amount) AS bigint) AS "amount"
            FROM account_transaction
            WHERE created_at >= :start AND created_at < :end
            GROUP BY 1, 2
            """)
    List<DailyTotal> dailyTotals(String zone, Instant start, Instant end);

    interface DailyTotal {

        LocalDate getDay();

        String getType();

        long getCount();

        long getAmount();
    }
}
