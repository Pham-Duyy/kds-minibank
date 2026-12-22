package com.kds.minibank.dto;

import com.kds.minibank.entity.Customer;
import java.time.Instant;
import java.time.LocalDate;

public record CustomerResponse(
        long id,
        String fullName,
        LocalDate dateOfBirth,
        String idNumber,
        String email,
        String phone,
        Instant createdAt) {

    public static CustomerResponse from(Customer c) {
        return new CustomerResponse(c.getId(), c.getFullName(), c.getDateOfBirth(),
                c.getIdNumber(), c.getEmail(), c.getPhone(), c.getCreatedAt());
    }
}
