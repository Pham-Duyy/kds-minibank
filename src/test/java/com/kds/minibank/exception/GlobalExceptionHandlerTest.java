package com.kds.minibank.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.context.request.WebRequest;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void notReadableBody_returns400InvalidJson() {
        HttpMessageNotReadableException ex =
                new HttpMessageNotReadableException("bad json", mock(HttpInputMessage.class));

        ResponseEntity<Object> response = handler.handleHttpMessageNotReadable(
                ex, new HttpHeaders(), HttpStatus.BAD_REQUEST, mock(WebRequest.class));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        ErrorResponse body = (ErrorResponse) response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.status()).isEqualTo(400);
        assertThat(body.errorCode()).isEqualTo("INVALID_JSON");
        assertThat(body.message()).isNotBlank();
        assertThat(body.timestamp()).isNotNull();
    }

    @Test
    void unsupportedMediaType_mapsTo415ErrorCode() {
        ResponseEntity<Object> response = handler.handleExceptionInternal(
                new RuntimeException("x"), null, new HttpHeaders(),
                HttpStatus.UNSUPPORTED_MEDIA_TYPE, mock(WebRequest.class));

        ErrorResponse body = (ErrorResponse) response.getBody();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        assertThat(body.errorCode()).isEqualTo("UNSUPPORTED_MEDIA_TYPE");
    }

    @Test
    void notAcceptable_mapsTo406ErrorCode() {
        ResponseEntity<Object> response = handler.handleExceptionInternal(
                new RuntimeException("x"), null, new HttpHeaders(),
                HttpStatus.NOT_ACCEPTABLE, mock(WebRequest.class));

        ErrorResponse body = (ErrorResponse) response.getBody();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_ACCEPTABLE);
        assertThat(body.errorCode()).isEqualTo("NOT_ACCEPTABLE");
    }
}
