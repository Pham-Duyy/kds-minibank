package com.kds.minibank.exception;

/** Ma loi nghiep vu (SRS muc 8.4). HTTP status do GlobalExceptionHandler quyet dinh. */
public enum ErrorCode {
    CUSTOMER_UNDERAGE,
    CUSTOMER_NOT_FOUND,
    ACCOUNT_NOT_FOUND,
    EMAIL_ALREADY_EXISTS,
    ID_NUMBER_ALREADY_EXISTS,
    ACCOUNT_LIMIT_REACHED
}
