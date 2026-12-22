package com.kds.minibank.repository;

import com.kds.minibank.entity.AccountTransaction;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountTransactionRepository extends JpaRepository<AccountTransaction, Long> {

    Optional<AccountTransaction> findByCreatedByAndIdempotencyKey(long createdBy, String idempotencyKey);
}
