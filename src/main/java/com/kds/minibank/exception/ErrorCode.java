package com.kds.minibank.exception;

/** Ma loi nghiep vu (SRS muc 8.4). HTTP status do GlobalExceptionHandler quyet dinh. */
public enum ErrorCode {
    INVALID_AMOUNT,
    CUSTOMER_UNDERAGE,
    IDEMPOTENCY_KEY_REQUIRED,
    UNAUTHENTICATED,
    CUSTOMER_NOT_FOUND,
    ACCOUNT_NOT_FOUND,
    EMAIL_ALREADY_EXISTS,
    ID_NUMBER_ALREADY_EXISTS,
    IDEMPOTENCY_KEY_REUSED,
    ACCOUNT_NOT_ACTIVE,
    INSUFFICIENT_BALANCE,
    ACCOUNT_LIMIT_REACHED
}
