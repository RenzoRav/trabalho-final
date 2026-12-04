package com.prf.accident_backend.config;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

@Configuration
public class OpenApiConfig {
    private static final String BEARER = "bearerAuth";
    private static final Set<String> PUBLIC_PATHS = Set.of("/api/health", "/api/auth/register", "/api/auth/login");

    @Bean
    public OpenAPI accidentApi() {
        Components components = new Components()
                .addSecuritySchemes(BEARER,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT"))
                .addSchemas("ProblemDetail", new ObjectSchema()
                        .addProperty("type", new StringSchema().format("uri"))
                        .addProperty("title", new StringSchema())
                        .addProperty("status", new IntegerSchema())
                        .addProperty("detail", new StringSchema())
                        .addProperty("instance", new StringSchema().format("uri-reference"))
                        .addProperty("errors", new ArraySchema().items(new ObjectSchema()
                                .addProperty("field", new StringSchema())
                                .addProperty("message", new StringSchema()))))
                .addResponses("BadRequest", problem("Dados, filtros ou parâmetros inválidos."))
                .addResponses("InvalidAccident", problem("Dados do sinistro inválidos."))
                .addResponses("Unauthorized", problem("Autenticação necessária ou token inválido."))
                .addResponses("InvalidCredentials", problem("E-mail ou senha inválidos."))
                .addResponses("Forbidden", problem("Acesso negado."))
                .addResponses("NotFound", problem("Registro não encontrado ou indisponível para este usuário."))
                .addResponses("Conflict", problem("E-mail já cadastrado."))
                .addResponses("BadGateway", problem("Falha na comunicação com a API Python ou resposta inválida."));
        components.getResponses().get("InvalidAccident").getContent().get(MediaType.APPLICATION_PROBLEM_JSON_VALUE)
                .example(Map.of(
                        "type", "about:blank",
                        "title", "Bad Request",
                        "status", 400,
                        "detail", "Verifique os campos informados.",
                        "instance", "/api/predict",
                        "errors", List.of(Map.of("field", "br", "message", "Valor fora do catálogo."))));

        return new OpenAPI()
                .info(new Info().title("API de gravidade de sinistros PRF").version("1.0.0")
                        .description("Cadastro de análises, predições e histórico de auditoria."))
                .components(components);
    }

    private ApiResponse problem(String description) {
        return new ApiResponse().description(description).content(new Content().addMediaType(
                MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                new io.swagger.v3.oas.models.media.MediaType()
                        .schema(new ObjectSchema().$ref("#/components/schemas/ProblemDetail"))));
    }

    @Bean
    public OpenApiCustomizer documentResponsesAndAuthentication() {
        return api -> api.getPaths().forEach((path, item) -> item.readOperations().forEach(operation -> {
            if (!PUBLIC_PATHS.contains(path)) {
                operation.setSecurity(List.of(new SecurityRequirement().addList(BEARER)));
                operation.getResponses().addApiResponse("401",
                        new ApiResponse().$ref("#/components/responses/Unauthorized"));
            }
            ApiResponse success = operation.getResponses().get("200");
            if (success != null && success.getContent() != null) {
                Content content = success.getContent();
                var json = content.remove(MediaType.ALL_VALUE);
                if (json != null) {
                    content.putIfAbsent(MediaType.APPLICATION_JSON_VALUE, json);
                }
            }
        }));
    }
}
