package com.boogilog.api.common;

import com.boogilog.api.common.auth.LoginUserFilter;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger 설정.
 * - 오른쪽 위 Authorize 버튼에 로그인 토큰을 넣으면 모든 요청에 붙는다.
 * - X-User-Id 칸은 서버가 토큰으로 채우니까 화면에서 숨긴다.
 */
@Configuration
public class OpenApiConfig {

    private static final String BEARER = "bearer";

    @Bean
    public OpenAPI openApi() {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes(BEARER,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer")
                                .description("POST /auth/login 응답의 token을 넣어요")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }

    @Bean
    public OperationCustomizer hideUserIdHeader() {
        return (operation, handlerMethod) -> {
            if (operation.getParameters() != null) {
                operation.getParameters().removeIf(p ->
                        "header".equals(p.getIn()) && LoginUserFilter.USER_HEADER.equalsIgnoreCase(p.getName()));
            }
            return operation;
        };
    }
}
