package com.kds.minibank.repository;

import com.kds.minibank.entity.AccountEntry;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountEntryRepository extends JpaRepository<AccountEntry, Long> {

    Optional<AccountEntry> findByTransactionIdAndAccountId(long transactionId, long accountId);
}
