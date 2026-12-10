package com.isswu.backend.auth;

import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.common.error.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;

/** 가입 입력 검증 (docs/api.md 1-8). 어긋나면 INVALID_INPUT. */
final class AuthRules {

    private static final int MIN_NICKNAME = 2;
    private static final int MAX_NICKNAME = 10;
    private static final int MAX_EMAIL = 254;
    private static final int MIN_PASSWORD = 8;
    private static final int MAX_PASSWORD = 64;
    /** BCrypt가 처리하는 최대 길이. */
    private static final int MAX_PASSWORD_BYTES = 72;
    private static final Pattern EMAIL = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");
    private static final Pattern LETTER = Pattern.compile("[A-Za-z]");
    private static final Pattern DIGIT = Pattern.compile("[0-9]");

    private AuthRules() {
    }

    /** @return 앞뒤 공백을 자른 닉네임 */
    static String nickname(String value) {
        String nickname = require(value).strip();
        int length = nickname.codePointCount(0, nickname.length());
        check(length >= MIN_NICKNAME && length <= MAX_NICKNAME);
        return nickname;
    }

    /** @return 소문자로 바꾼 이메일 */
    static String email(String value) {
        String email = require(value);
        check(email.length() <= MAX_EMAIL && EMAIL.matcher(email).matches());
        return email.toLowerCase(Locale.ROOT);
    }

    static String newPassword(String value) {
        String password = require(value);
        check(password.length() >= MIN_PASSWORD
                && password.length() <= MAX_PASSWORD
                && fitsBcrypt(password)
                && LETTER.matcher(password).find()
                && DIGIT.matcher(password).find());
        return password;
    }

    static boolean fitsBcrypt(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length <= MAX_PASSWORD_BYTES;
    }

    static String require(String value) {
        check(value != null && !value.isBlank());
        return value;
    }

    private static void check(boolean valid) {
        if (!valid) {
            throw new ApiException(ErrorCode.INVALID_INPUT);
        }
    }
}
