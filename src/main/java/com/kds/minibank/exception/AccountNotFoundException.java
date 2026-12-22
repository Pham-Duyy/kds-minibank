package com.kds.minibank.exception;

public class AccountNotFoundException extends BusinessException {

    public AccountNotFoundException(long id) {
        super(ErrorCode.ACCOUNT_NOT_FOUND, "Tai khoan khong ton tai: " + id);
    }
}
