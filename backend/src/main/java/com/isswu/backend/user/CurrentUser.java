package com.isswu.backend.user;

import io.swagger.v3.oas.annotations.Parameter;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 컨트롤러 파라미터에 붙이면 요청한 {@link User}를 넣어 줌. Authorization 헤더가 있으면 토큰 기준,
 * 없으면 X-Guest-Id 기준임.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Parameter(hidden = true)
public @interface CurrentUser {

    /** true면 게스트를 받지 않고 토큰이 있어야 함. */
    boolean loginRequired() default false;
}
