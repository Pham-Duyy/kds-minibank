package com.kds.minibank.dto;

import com.kds.minibank.entity.Customer;
import java.time.Instant;
import java.time.LocalDate;

/** temporaryPassword chi xuat hien mot lan, trong response nay (UC-02). */
public record RegisterCustomerResponse(
        long id,
        String fullName,
        LocalDate dateOfBirth,
        String idNumber,
        String email,
        String phone,
        Instant createdAt,
        String username,
        String temporaryPassword,
        Instant temporaryPasswordExpiresAt) {

    public static RegisterCustomerResponse of(Customer c, String username,
            String temporaryPassword, Instant expiresAt) {
        return new RegisterCustomerResponse(c.getId(), c.getFullName(), c.getDateOfBirth(),
                c.getIdNumber(), c.getEmail(), c.getPhone(), c.getCreatedAt(),
                username, temporaryPassword, expiresAt);
    }

    /** Khong de mat khau tam lot vao log. */
    @Override
    public String toString() {
        return "RegisterCustomerResponse[id=" + id + ", temporaryPassword=***]";
    }
}
