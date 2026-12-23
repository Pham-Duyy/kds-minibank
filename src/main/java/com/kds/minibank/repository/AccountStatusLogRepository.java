package com.kds.minibank.repository;

import com.kds.minibank.entity.AccountStatusLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountStatusLogRepository extends JpaRepository<AccountStatusLog, Long> {
}
