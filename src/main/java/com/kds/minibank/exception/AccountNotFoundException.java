package com.kds.minibank.exception;

public class AccountNotFoundException extends RuntimeException {

    public static final String ERROR_CODE = "ACCOUNT_NOT_FOUND";

    public AccountNotFoundException(long id) {
        super("Tai khoan khong ton tai: " + id);
    }

    public String getErrorCode() {
        return ERROR_CODE;
    }
}
