package com.isswu.backend.common.error;

import com.fasterxml.jackson.annotation.JsonInclude;

/** 에러 응답 본문 (docs/api.md 0-3). {@code shopName}은 UNSUPPORTED_SHOP에서 알려진 쇼핑몰일 때만 있고 없으면 필드를 뺌. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(ErrorCode code, String message, String shopName) {

    public ErrorResponse(ErrorCode code, String message) {
        this(code, message, null);
    }

    public static ErrorResponse of(ErrorCode code) {
        return new ErrorResponse(code, code.message());
    }
}
