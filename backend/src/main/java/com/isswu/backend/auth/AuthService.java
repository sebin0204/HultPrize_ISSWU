package com.isswu.backend.auth;

import com.isswu.backend.auth.AuthDto.LoginRequest;
import com.isswu.backend.auth.AuthDto.NicknameRequest;
import com.isswu.backend.auth.AuthDto.SignupRequest;
import com.isswu.backend.auth.AuthDto.TokenResponse;
import com.isswu.backend.auth.AuthDto.UserInfo;
import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.common.error.ErrorCode;
import com.isswu.backend.user.User;
import com.isswu.backend.user.UserRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** 회원가입과 로그인. */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final JwtTokens jwtTokens;
    private final TransactionTemplate transaction;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    /** 없는 이메일도 비밀번호를 비교해 응답 시간으로 가입 여부가 드러나지 않게 함. */
    private final String dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());

    AuthService(UserRepository userRepository, JwtTokens jwtTokens, TransactionTemplate transaction) {
        this.userRepository = userRepository;
        this.jwtTokens = jwtTokens;
        this.transaction = transaction;
    }

    /**
     * 게스트 ID가 오면 그 게스트의 행을 계정으로 바꿔 프로필·검사 기록을 그대로 이어 붙임. 게스트 ID는 계정과 끊김.
     */
    public TokenResponse signup(SignupRequest request, Optional<UUID> guestId) {
        String nickname = AuthRules.nickname(request.nickname());
        String email = AuthRules.email(request.email());
        String hash = passwordEncoder.encode(AuthRules.newPassword(request.password()));
        try {
            return transaction.execute(status -> register(guestId, nickname, email, hash));
        } catch (DataIntegrityViolationException e) {
            // 같은 이메일의 가입이 동시에 들어와 다른 쪽이 먼저 저장한 경우
            if (userRepository.findByEmail(email).isPresent()) {
                throw new ApiException(ErrorCode.EMAIL_DUPLICATED);
            }
            throw e;
        }
    }

    private TokenResponse register(Optional<UUID> guestId, String nickname, String email, String hash) {
        if (userRepository.findByEmail(email).isPresent()) {
            throw new ApiException(ErrorCode.EMAIL_DUPLICATED);
        }
        User user = guestId.flatMap(userRepository::findGuestForUpdate)
                .orElseGet(() -> new User(UUID.randomUUID()));
        user.register(nickname, email, hash);
        return token(userRepository.saveAndFlush(user));
    }

    /** 닉네임 규칙은 가입 때와 같고 중복을 허용함. */
    public UserInfo changeNickname(long userId, NicknameRequest request) {
        String nickname = AuthRules.nickname(request.nickname());
        return transaction.execute(status -> {
            User user = userRepository.findForUpdate(userId).orElseThrow();
            user.changeNickname(nickname);
            return new UserInfo(user.getNickname(), user.getEmail());
        });
    }

    /** 게스트 데이터는 합치지 않음. */
    public TokenResponse login(LoginRequest request) {
        String email = AuthRules.email(request.email());
        String password = AuthRules.require(request.password());
        Optional<User> user = userRepository.findByEmail(email);
        boolean matches = AuthRules.fitsBcrypt(password)
                && passwordEncoder.matches(password, user.map(User::getPasswordHash).orElse(dummyHash));
        if (user.isEmpty() || !matches) {
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS);
        }
        return token(user.get());
    }

    private TokenResponse token(User user) {
        return new TokenResponse(jwtTokens.issue(user.getId()), new UserInfo(user.getNickname(), user.getEmail()));
    }
}
