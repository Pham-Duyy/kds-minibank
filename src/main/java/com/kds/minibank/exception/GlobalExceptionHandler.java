package com.kds.minibank.exception;

import java.time.Instant;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.hibernate.exception.ConstraintViolationException;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tools.jackson.core.exc.InputCoercionException;
import tools.jackson.databind.exc.MismatchedInputException;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusiness(BusinessException e) {
        return build(statusOf(e.getCode()), e.getErrorCode(), e.getMessage());
    }

    /**
     * Hai yeu cau trung nhau den cung luc: buoc kiem tra o Service deu qua, rang buoc UNIQUE chan yeu cau sau.
     * Doi thanh ma 409 tuong ung (SRS muc 8.4).
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolation(DataIntegrityViolationException e) {
        String constraint = e.getCause() instanceof ConstraintViolationException c ? c.getConstraintName() : null;
        return switch (constraint) {
            // username cua khach chinh la email
            case "uk_customer_email", "uk_app_user_username" ->
                    build(HttpStatus.CONFLICT, ErrorCode.EMAIL_ALREADY_EXISTS.name(), "Email da duoc su dung");
            case "uk_customer_id_number" ->
                    build(HttpStatus.CONFLICT, ErrorCode.ID_NUMBER_ALREADY_EXISTS.name(), "So giay to da duoc su dung");
            case "uk_saved_recipient_customer_account" ->
                    build(HttpStatus.CONFLICT, ErrorCode.RECIPIENT_EXISTS.name(), "Tai khoan nay da co trong danh ba");
            case null, default -> handleUnexpected(e);
        };
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Tham so khong hop le: " + e.getName());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception e) {
        log.error("Unexpected error", e);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Loi he thong");
    }

    /**
     * Loi framework (405, 404 NoResourceFound, 415, JSON sai...) giu nguyen HTTP status
     * nhung tra ve dung dinh dang ErrorResponse thay vi ProblemDetail.
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, @Nullable Object body,
            HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        HttpStatus status = HttpStatus.valueOf(statusCode.value());
        if (status.is5xxServerError()) {
            log.error("Framework error", ex);
        }
        String message = status.is5xxServerError() ? "Loi he thong" : status.getReasonPhrase();
        ErrorResponse error = new ErrorResponse(status.value(), frameworkErrorCode(status), message, Instant.now());
        return ResponseEntity.status(statusCode).headers(headers).body(error);
    }

    /**
     * Body khong phai JSON hop le: INVALID_JSON. JSON dung cu phap nhung sai kieu du lieu
     * (vi du ngay sinh "abc"): VALIDATION_ERROR (SRS muc 8.4).
     */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        boolean wrongType = ex.getCause() instanceof MismatchedInputException
                || ex.getCause() instanceof InputCoercionException;
        ErrorResponse error = new ErrorResponse(HttpStatus.BAD_REQUEST.value(),
                wrongType ? "VALIDATION_ERROR" : "INVALID_JSON",
                wrongType ? "Du lieu sai dinh dang" : "Body khong phai JSON hop le", Instant.now());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).headers(headers).body(error);
    }

    /** Loi tu @Valid: chi neu ten truong, khong tra lai gia tri nguoi dung da gui. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        return validationError(ex.getBindingResult().getFieldErrors().stream().map(FieldError::getField), headers);
    }

    /** Loi rang buoc tren tham so URL, header (co the kem body) cua controller. */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
            HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        return validationError(ex.getParameterValidationResults().stream()
                .flatMap(result -> result instanceof ParameterErrors errors
                        ? errors.getFieldErrors().stream().map(FieldError::getField)
                        : Stream.of(result.getMethodParameter().getParameterName())), headers);
    }

    private static ResponseEntity<Object> validationError(Stream<String> fields, HttpHeaders headers) {
        String names = fields.distinct().sorted().collect(Collectors.joining(", "));
        ErrorResponse error = new ErrorResponse(HttpStatus.BAD_REQUEST.value(), "VALIDATION_ERROR",
                "Du lieu khong hop le: " + names, Instant.now());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).headers(headers).body(error);
    }

    private static HttpStatus statusOf(ErrorCode code) {
        return switch (code) {
            case INVALID_AMOUNT, SAME_ACCOUNT_TRANSFER, CUSTOMER_UNDERAGE, IDEMPOTENCY_KEY_REQUIRED,
                    WRONG_CURRENT_PASSWORD, WEAK_PASSWORD -> HttpStatus.BAD_REQUEST;
            case UNAUTHENTICATED, INVALID_CREDENTIALS, TEMP_PASSWORD_EXPIRED, STAFF_DISABLED -> HttpStatus.UNAUTHORIZED;
            case ACCESS_DENIED, PASSWORD_CHANGE_REQUIRED, ACCOUNT_ACCESS_DENIED -> HttpStatus.FORBIDDEN;
            case CUSTOMER_NOT_FOUND, STAFF_NOT_FOUND, ACCOUNT_NOT_FOUND, TRANSACTION_NOT_FOUND,
                 DESTINATION_ACCOUNT_NOT_FOUND, RECIPIENT_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case EMAIL_ALREADY_EXISTS, USERNAME_ALREADY_EXISTS, ID_NUMBER_ALREADY_EXISTS, IDEMPOTENCY_KEY_REUSED,
                 ACCOUNT_NOT_ACTIVE, INSUFFICIENT_BALANCE, DAILY_LIMIT_EXCEEDED, ACCOUNT_LIMIT_REACHED,
                 INVALID_STATUS_TRANSITION, ACCOUNT_BALANCE_NOT_ZERO, RECIPIENT_EXISTS -> HttpStatus.CONFLICT;
        };
    }

    private static String frameworkErrorCode(HttpStatus status) {
        return switch (status) {
            case NOT_FOUND -> "RESOURCE_NOT_FOUND";
            case METHOD_NOT_ALLOWED -> "METHOD_NOT_ALLOWED";
            case UNSUPPORTED_MEDIA_TYPE -> "UNSUPPORTED_MEDIA_TYPE";
            case NOT_ACCEPTABLE -> "NOT_ACCEPTABLE";
            case INTERNAL_SERVER_ERROR -> "INTERNAL_ERROR";
            default -> status.is4xxClientError() ? "VALIDATION_ERROR" : "INTERNAL_ERROR";
        };
    }

    private ResponseEntity<ErrorResponse> build(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status)
                .body(new ErrorResponse(status.value(), code, message, Instant.now()));
    }
}
