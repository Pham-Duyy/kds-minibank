package com.kds.minibank.exception;

import java.time.Instant;

public record ErrorResponse(int status, String errorCode, String message, Instant timestamp) {
}
