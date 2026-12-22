package com.kds.minibank.repository;

import com.kds.minibank.entity.Account;
import com.kds.minibank.entity.AccountStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AccountRepository extends JpaRepository<Account, Long> {

    long countByCustomerIdAndStatusNot(long customerId, AccountStatus status);

    @Query(value = "SELECT nextval('account_number_seq')", nativeQuery = true)
    long nextAccountNumber();
}
