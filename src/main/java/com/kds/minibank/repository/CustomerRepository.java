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

    /** Spring Data tu escape % va _ trong name, nen chung duoc tim nhu ky tu thuong. */
    Page<Customer> findByFullNameContainingIgnoreCase(String name, Pageable pageable);

    /** SELECT ... FOR UPDATE: giu ban ghi khach hang toi khi transaction ket thuc (BR-16). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Customer c WHERE c.id = :id")
    Optional<Customer> findByIdForUpdate(long id);
}
