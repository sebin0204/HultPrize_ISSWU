package com.isswu.backend.config;

import com.isswu.backend.user.CurrentUser;
import com.isswu.backend.user.CurrentUserArgumentResolver;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.HeaderParameter;
import java.util.Arrays;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    /** 게스트 식별이 필요한 API에 X-Guest-Id 헤더 입력란을 표시함. */
    @Bean
    public OperationCustomizer guestIdHeader() {
        return (operation, handlerMethod) -> {
            boolean needsUser = Arrays.stream(handlerMethod.getMethodParameters())
                    .anyMatch(parameter -> parameter.hasParameterAnnotation(CurrentUser.class));
            if (needsUser) {
                operation.addParametersItem(new HeaderParameter()
                        .name(CurrentUserArgumentResolver.HEADER)
                        .description("FE가 만든 게스트 UUID")
                        .required(true)
                        .schema(new StringSchema().format("uuid")));
            }
            return operation;
        };
    }
}
