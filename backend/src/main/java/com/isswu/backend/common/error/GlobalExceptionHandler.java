package com.isswu.backend.common.error;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApiException(ApiException e) {
        return ResponseEntity.status(e.code().status()).body(new ErrorResponse(e.code(), e.getMessage(), e.shopName()));
    }

    /** Spring MVC가 던지는 예외도 같은 에러 형식으로 바꿈. 5xx는 대응하는 코드가 없어 기본 동작을 따름. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        if (!statusCode.is4xxClientError()) {
            return super.handleExceptionInternal(ex, body, headers, statusCode, request);
        }
        ErrorCode code = statusCode.isSameCodeAs(HttpStatus.NOT_FOUND) ? ErrorCode.NOT_FOUND : ErrorCode.INVALID_INPUT;
        return super.handleExceptionInternal(ex, ErrorResponse.of(code), headers, code.status(), request);
    }
}
