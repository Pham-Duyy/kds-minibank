package com.kds.minibank.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;

/** UC-03: tim khach theo dung mot trong hai so. Gui trong body de CCCD khong nam tren URL. */
public record CustomerSearchRequest(
        @Pattern(regexp = "[0-9]{10}") String accountNumber,
        @Pattern(regexp = "[0-9]{12}") String idNumber) {

    /** Ten ham thanh ten truong trong thong bao loi: "accountNumberOrIdNumber". */
    @AssertTrue
    public boolean isAccountNumberOrIdNumber() {
        return (accountNumber == null) != (idNumber == null);
    }

    /** Khong de CCCD lot vao log. */
    @Override
    public String toString() {
        return "CustomerSearchRequest[accountNumber=***, idNumber=***]";
    }
}
