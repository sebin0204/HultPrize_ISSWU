package com.isswu.backend.common.error;

public class ApiException extends RuntimeException {

    private final ErrorCode code;
    private final String shopName;

    public ApiException(ErrorCode code) {
        this(code, code.message());
    }

    /** 상황에 맞는 안내가 필요할 때 기본 문구 대신 씀. */
    public ApiException(ErrorCode code, String message) {
        this(code, message, null);
    }

    /** UNSUPPORTED_SHOP에서 알려진 쇼핑몰의 이름을 응답에 담을 때 씀 (docs/api.md 0-3). */
    public ApiException(ErrorCode code, String message, String shopName) {
        super(message);
        this.code = code;
        this.shopName = shopName;
    }

    /** 알려진 미지원 쇼핑몰의 이름. 없으면 null. */
    public String shopName() {
        return shopName;
    }

    public ErrorCode code() {
        return code;
    }
}
