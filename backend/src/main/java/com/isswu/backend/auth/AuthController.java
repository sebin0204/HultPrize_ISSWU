package com.isswu.backend.auth;

import com.isswu.backend.auth.AuthDto.LoginRequest;
import com.isswu.backend.auth.AuthDto.NicknameRequest;
import com.isswu.backend.auth.AuthDto.SignupRequest;
import com.isswu.backend.auth.AuthDto.TokenResponse;
import com.isswu.backend.auth.AuthDto.UserInfo;
import com.isswu.backend.user.CurrentUser;
import com.isswu.backend.user.CurrentUserArgumentResolver;
import com.isswu.backend.user.User;
import io.swagger.v3.oas.annotations.Operation;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 회원가입·로그인 API. 가입과 로그인은 Authorization 헤더를 읽지 않음. */
@RestController
@RequestMapping("/api")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @Operation(summary = "회원가입", description = "X-Guest-Id를 함께 보내면 그 게스트의 프로필·검사 기록을 이어 붙임")
    @PostMapping("/auth/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public TokenResponse signup(
            @RequestHeader(name = CurrentUserArgumentResolver.HEADER, required = false) String guestId,
            @RequestBody SignupRequest request) {
        return authService.signup(
                request, Optional.ofNullable(guestId).map(CurrentUserArgumentResolver::parseGuestId));
    }

    @Operation(summary = "로그인")
    @PostMapping("/auth/login")
    public TokenResponse login(@RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @Operation(summary = "내 정보 (토큰 필요)")
    @GetMapping("/me")
    public UserInfo me(@CurrentUser(loginRequired = true) User user) {
        return new UserInfo(user.getNickname(), user.getEmail());
    }

    @Operation(summary = "닉네임 변경 (토큰 필요)")
    @PutMapping("/me")
    public UserInfo changeNickname(
            @CurrentUser(loginRequired = true) User user, @RequestBody NicknameRequest request) {
        return authService.changeNickname(user.getId(), request);
    }
}
