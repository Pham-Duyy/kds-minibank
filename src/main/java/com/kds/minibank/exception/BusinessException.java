package com.kds.minibank.exception;

/** Loi nghiep vu do tang Service nem ra; khong biet gi ve HTTP. */
public class BusinessException extends RuntimeException {

    private final ErrorCode code;

    public BusinessException(ErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    public ErrorCode getCode() {
        return code;
    }

    public String getErrorCode() {
        return code.name();
    }
}
