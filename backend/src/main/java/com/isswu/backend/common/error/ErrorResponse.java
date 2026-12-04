package com.isswu.backend.common.error;

/** 에러 응답 본문 (docs/api.md 0-3). */
public record ErrorResponse(ErrorCode code, String message) {

    public static ErrorResponse of(ErrorCode code) {
        return new ErrorResponse(code, code.message());
    }
}
