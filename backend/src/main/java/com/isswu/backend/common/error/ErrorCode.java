package com.isswu.backend.common.error;

import org.springframework.http.HttpStatus;

/** 에러 코드. 값과 HTTP 상태는 docs/codes.md 5절을 따름. */
public enum ErrorCode {
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "요청 형식이 잘못됐어요."),
    UNSUPPORTED_SHOP(HttpStatus.BAD_REQUEST, "아직 지원하지 않는 쇼핑몰이에요. 캡처로 검사해 주세요."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "찾을 수 없어요."),
    CRAWL_FAILED(HttpStatus.BAD_GATEWAY, "상품 정보를 가져오지 못했어요. 캡처로 검사해 주세요."),
    ANALYSIS_FAILED(HttpStatus.BAD_GATEWAY, "분석에 실패했어요. 잠시 후 다시 시도해 주세요."),
    EMAIL_DUPLICATED(HttpStatus.CONFLICT, "이미 가입된 이메일이에요"),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 맞지 않아요"),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "로그인이 필요해요.");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus status() {
        return status;
    }

    public String message() {
        return message;
    }
}
