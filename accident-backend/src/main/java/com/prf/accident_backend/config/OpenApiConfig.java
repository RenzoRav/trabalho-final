package com.prf.accident_backend.config;

import java.util.List;
import java.util.Set;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

@Configuration
public class OpenApiConfig {
    private static final String BEARER = "bearerAuth";
    private static final Set<String> PUBLIC_PATHS = Set.of("/api/health", "/api/auth/register", "/api/auth/login");

    @Bean
    public OpenAPI accidentApi() {
        return new OpenAPI()
                .info(new Info().title("API de gravidade de sinistros PRF").version("1.0.0")
                        .description("Cadastro de análises, predições e histórico de auditoria."))
                .components(new Components().addSecuritySchemes(BEARER,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")));
    }

    @Bean
    public OpenApiCustomizer documentAuthentication() {
        return api -> api.getPaths().forEach((path, item) -> {
            if (!PUBLIC_PATHS.contains(path)) {
                item.readOperations().forEach(operation ->
                        operation.setSecurity(List.of(new SecurityRequirement().addList(BEARER))));
            }
        });
    }
}
