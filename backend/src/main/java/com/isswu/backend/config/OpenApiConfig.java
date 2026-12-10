package com.isswu.backend.config;

import com.isswu.backend.user.CurrentUser;
import com.isswu.backend.user.CurrentUserArgumentResolver;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.HeaderParameter;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.util.Arrays;
import java.util.Objects;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String BEARER = "bearerAuth";

    /** Swagger의 Authorize 버튼에 토큰을 넣을 수 있게 함. */
    @Bean
    public OpenAPI openApi() {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes(
                        BEARER,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")));
    }

    /** 사용자 식별이 필요한 API에 토큰 사용 표시와 X-Guest-Id 헤더 입력란을 붙임. */
    @Bean
    public OperationCustomizer guestIdHeader() {
        return (operation, handlerMethod) -> {
            Arrays.stream(handlerMethod.getMethodParameters())
                    .map(parameter -> parameter.getParameterAnnotation(CurrentUser.class))
                    .filter(Objects::nonNull)
                    .findFirst()
                    .ifPresent(currentUser -> {
                        operation.addSecurityItem(new SecurityRequirement().addList(BEARER));
                        if (!currentUser.loginRequired()) {
                            operation.addParametersItem(new HeaderParameter()
                                    .name(CurrentUserArgumentResolver.HEADER)
                                    .description("FE가 만든 게스트 UUID. 토큰이 없으면 필수")
                                    .required(false)
                                    .schema(new StringSchema().format("uuid")));
                        }
                    });
            return operation;
        };
    }
}
