package com.kds.minibank.repository;

import com.kds.minibank.entity.Account;
import com.kds.minibank.entity.AccountStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface AccountRepository extends JpaRepository<Account, Long> {

    /** SELECT ... FOR UPDATE: goi truoc khi kiem tra dieu kien va doi so du (BR-16). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Account a WHERE a.id = :id")
    Optional<Account> findByIdForUpdate(long id);

    Optional<Account> findByAccountNumber(String accountNumber);

    boolean existsByIdAndCustomerId(long id, long customerId);

    long countByCustomerIdAndStatusNot(long customerId, AccountStatus status);

    Page<Account> findByCustomerId(long customerId, Pageable pageable);

    @Query(value = "SELECT nextval('account_number_seq')", nativeQuery = true)
    long nextAccountNumber();

    @Query("SELECT a.status AS status, COUNT(a) AS count, SUM(a.balance) AS balance FROM Account a GROUP BY a.status")
    List<StatusTotal> totalsByStatus();

    interface StatusTotal {

        AccountStatus getStatus();

        long getCount();

        long getBalance();
    }
}
