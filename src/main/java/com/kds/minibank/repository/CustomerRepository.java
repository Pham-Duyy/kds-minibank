package com.kds.minibank.repository;

import com.kds.minibank.entity.Customer;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    boolean existsByEmail(String email);

    boolean existsByIdNumber(String idNumber);

    /** name da bo dau. Spring Data tu escape % va _, nen chung duoc tim nhu ky tu thuong. */
    Page<Customer> findByFullNameSearchContaining(String name, Pageable pageable);

    Page<Customer> findByIdNumber(String idNumber, Pageable pageable);

    /** Tim chu tai khoan, ke ca khi tai khoan da dong. */
    @Query("SELECT c FROM Customer c JOIN Account a ON a.customerId = c.id WHERE a.accountNumber = :accountNumber")
    Page<Customer> findByAccountNumber(String accountNumber, Pageable pageable);

    /** SELECT ... FOR UPDATE: giu ban ghi khach hang toi khi transaction ket thuc (BR-16). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Customer c WHERE c.id = :id")
    Optional<Customer> findByIdForUpdate(long id);
}
