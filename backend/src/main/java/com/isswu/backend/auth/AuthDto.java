package com.isswu.backend.auth;

/**
 * 가입·로그인 요청과 응답 (docs/api.md 1-8). 검증은 {@link AuthRules}에서 함. 검증 애너테이션을 쓰면
 * 거절한 값이 예외 메시지에 남음. 같은 이유로 비밀번호와 토큰은 {@code toString}에 담지 않음.
 */
public final class AuthDto {

    private AuthDto() {
    }

    public record SignupRequest(String nickname, String email, String password) {

        @Override
        public String toString() {
            return "SignupRequest";
        }
    }

    public record LoginRequest(String email, String password) {

        @Override
        public String toString() {
            return "LoginRequest";
        }
    }

    public record NicknameRequest(String nickname) {
    }

    public record UserInfo(String nickname, String email) {
    }

    public record TokenResponse(String accessToken, UserInfo user) {

        @Override
        public String toString() {
            return "TokenResponse";
        }
    }
}
