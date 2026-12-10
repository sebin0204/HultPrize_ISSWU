package com.isswu.backend.user;

import com.isswu.backend.auth.JwtTokens;
import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.common.error.ErrorCode;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

@Component
public class CurrentUserArgumentResolver implements HandlerMethodArgumentResolver {

    public static final String HEADER = "X-Guest-Id";

    private static final Pattern UUID_PATTERN =
            Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    private static final String BEARER = "Bearer ";

    private final GuestUserService guestUserService;
    private final UserRepository userRepository;
    private final JwtTokens jwtTokens;

    public CurrentUserArgumentResolver(
            GuestUserService guestUserService, UserRepository userRepository, JwtTokens jwtTokens) {
        this.guestUserService = guestUserService;
        this.userRepository = userRepository;
        this.jwtTokens = jwtTokens;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(CurrentUser.class);
    }

    @Override
    public User resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer mavContainer,
            NativeWebRequest webRequest,
            WebDataBinderFactory binderFactory) {
        String authorization = webRequest.getHeader(HttpHeaders.AUTHORIZATION);
        // 헤더가 있으면 게스트로 넘어가지 않음
        if (authorization != null) {
            return authenticate(authorization);
        }
        if (parameter.getParameterAnnotation(CurrentUser.class).loginRequired()) {
            throw new ApiException(ErrorCode.UNAUTHORIZED);
        }
        return guestUserService.findOrCreate(parseGuestId(webRequest.getHeader(HEADER)));
    }

    /** X-Guest-Id 헤더 값. UUID가 아니면 INVALID_INPUT. */
    public static UUID parseGuestId(String header) {
        if (header == null || !UUID_PATTERN.matcher(header).matches()) {
            throw new ApiException(ErrorCode.INVALID_INPUT);
        }
        return UUID.fromString(header);
    }

    private User authenticate(String authorization) {
        if (!authorization.regionMatches(true, 0, BEARER, 0, BEARER.length())) {
            throw new ApiException(ErrorCode.UNAUTHORIZED);
        }
        OptionalLong userId = jwtTokens.userId(authorization.substring(BEARER.length()).strip());
        if (userId.isEmpty()) {
            throw new ApiException(ErrorCode.UNAUTHORIZED);
        }
        return userRepository
                .findById(userId.getAsLong())
                .filter(user -> user.getEmail() != null)
                .orElseThrow(() -> new ApiException(ErrorCode.UNAUTHORIZED));
    }
}
