package com.kds.minibank.repository;

import com.kds.minibank.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    boolean existsByEmail(String email);

    boolean existsByIdNumber(String idNumber);
}
