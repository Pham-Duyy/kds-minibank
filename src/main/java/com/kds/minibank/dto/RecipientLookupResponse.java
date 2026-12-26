package com.kds.minibank.dto;

/** Khong tra trang thai tai khoan: nguoi gui khong duoc biet tai khoan cua nguoi khac co bi khoa hay khong. */
public record RecipientLookupResponse(String accountNumber, String maskedName) {
}
