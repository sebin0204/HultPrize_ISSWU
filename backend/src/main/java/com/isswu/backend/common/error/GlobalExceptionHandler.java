package com.isswu.backend.common.error;

import com.isswu.backend.inspection.CaptureImages;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApiException(ApiException e) {
        return ResponseEntity.status(e.code().status()).body(new ErrorResponse(e.code(), e.getMessage(), e.shopName()));
    }

    /**
     * Spring이 업로드 크기(장당 10MB, 요청 50MB)를 넘겨 거절한 경우. 컨트롤러에 닿기 전에 던져져 여기서만 잡을 수 있음.
     * 멀티파트를 받는 요청은 캡처 검사뿐이라 캡처 문구를 씀.
     */
    @Override
    protected ResponseEntity<Object> handleMaxUploadSizeExceededException(
            MaxUploadSizeExceededException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return invalidCapture(CaptureImages.UPLOAD_LIMIT_MESSAGE);
    }

    /** 캡처 검사에서 {@code images} 파트가 없는 경우. 올린 장 수가 0이라는 뜻이라 개수 문구를 씀. */
    @Override
    protected ResponseEntity<Object> handleMissingServletRequestPart(
            MissingServletRequestPartException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return invalidCapture(CaptureImages.COUNT_MESSAGE);
    }

    private static ResponseEntity<Object> invalidCapture(String message) {
        return ResponseEntity.status(ErrorCode.INVALID_INPUT.status())
                .body(new ErrorResponse(ErrorCode.INVALID_INPUT, message));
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
