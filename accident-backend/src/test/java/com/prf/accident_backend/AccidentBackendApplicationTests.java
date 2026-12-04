package com.prf.accident_backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.prf.accident_backend.dto.AccidentResponse;
import com.prf.accident_backend.dto.Contribution;
import com.prf.accident_backend.dto.LocalExplanation;

import feign.Client;
import feign.Request;
import feign.Response;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:accident;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "admin.email=admin@example.com",
        "python.api.url=http://model.test:8765",
        "app.cors.allowed-origins=http://localhost:5173"
})
@AutoConfigureMockMvc
@Import(AccidentBackendApplicationTests.ModelFixture.class)
class AccidentBackendApplicationTests {
    private static final String TEST_PASSWORD = UUID.randomUUID().toString();
    private static final String CASE = """
            {
              "tipo_envolvido":"Condutor", "tipo_veiculo":"Automóvel",
              "tipo_acidente":"Colisão traseira", "br":"BR-316", "dia_semana":"sábado",
              "fase_dia":"Plena Noite", "condicao_metereologica":"Nublado",
              "tipo_pista":"Simples", "uso_solo":"Sim", "faixa_etaria":"45-59",
              "hora":1, "trecho_km":410, "idade_veiculo":28,
              "tracado_aclive":0, "tracado_curva":0, "tracado_declive":0, "tracado_em_obras":0,
              "tracado_intersecao_de_vias":0, "tracado_ponte":0, "tracado_reta":1,
              "tracado_retorno_regulamentado":0, "tracado_rotatoria":0, "tracado_viaduto":0,
              "tracado_outros":0
            }
            """;

    @Autowired private MockMvc mvc;
    @Autowired private JsonMapper mapper;
    @Autowired private StubModel model;
    @Autowired private JdbcTemplate jdbc;

    @DynamicPropertySource
    static void secrets(DynamicPropertyRegistry properties) {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        String secret = Base64.getEncoder().encodeToString(key);
        properties.add("jwt.secret", () -> secret);
        properties.add("admin.password", () -> TEST_PASSWORD);
    }

    @BeforeEach
    void modelResponses() {
        var explanation = new LocalExplanation("PermutationSHAP", 0.21,
                List.of(new Contribution("tipo_veiculo", 0.24, "aumenta")));
        model.response = new AccidentResponse("1.0.0", "svc", 0.45,
                1, "grave_ou_obito", "alto", 0.06, 0.12, explanation);
        model.unavailable = false;
        model.predictionStatus = 200;
        model.predictionCalls = 0;
    }

    @Test
    void documentsSecurityAndServesModelInformation() throws Exception {
        String token = register("model@example.com").get("token").asText();
        mvc.perform(get("/api/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.model_version").value("1.0.0"));
        mvc.perform(get("/api/model")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").exists());
        mvc.perform(auth(get("/api/model"), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.versao_modelo").value("1.0.0"));
        mvc.perform(auth(get("/api/model-card"), token)).andExpect(status().isOk())
                .andExpect(content().string("# Model card"));
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.paths['/api/analyses'].post.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.paths['/api/auth/login'].post.security").doesNotExist());
        mvc.perform(options("/api/predict").header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"));
    }

    @Test
    void documentsActualStatusesBodiesAndLocationHeaders() throws Exception {
        JsonNode docs = body(mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn());
        JsonNode paths = docs.path("paths");
        assertResponses(paths, "/api/predict", "post", "201", "400", "401", "502");
        assertResponses(paths, "/api/health", "get", "200", "502");
        assertResponses(paths, "/api/model", "get", "200", "401", "502");
        assertResponses(paths, "/api/model-card", "get", "200", "401", "502");
        assertResponses(paths, "/api/auth/register", "post", "201", "400", "409");
        assertResponses(paths, "/api/auth/login", "post", "200", "400", "401");
        assertResponses(paths, "/api/analyses", "post", "201", "400", "401");
        assertResponses(paths, "/api/analyses", "get", "200", "401");
        assertResponses(paths, "/api/analyses/{id}", "get", "200", "400", "401", "404");
        assertResponses(paths, "/api/analyses/{id}", "put", "200", "400", "401", "404");
        assertResponses(paths, "/api/analyses/{id}", "delete", "204", "400", "401", "404");
        assertResponses(paths, "/api/analyses/{id}/predictions", "post", "201", "400", "401", "404", "502");
        assertResponses(paths, "/api/analyses/{id}/predictions", "get", "200", "400", "401", "404");
        assertResponses(paths, "/api/predictions", "get", "200", "400", "401", "403");
        assertResponses(paths, "/api/predictions/{id}", "get", "200", "400", "401", "404");
        assertResponses(paths, "/api/predictions/{id}/review", "post", "200", "400", "401", "404");
        assertResponses(paths, "/api/users", "get", "200", "401", "403");
        assertResponses(paths, "/api/users/me", "get", "200", "401", "404");
        assertResponses(paths, "/api/users/{id}", "get", "200", "400", "401", "403", "404");
        assertResponses(paths, "/api/users/{id}", "put", "200", "400", "401", "403", "404");
        assertResponses(paths, "/api/users/{id}", "delete", "204", "400", "401", "403", "404");

        for (String path : List.of("/api/predict", "/api/analyses", "/api/analyses/{id}/predictions")) {
            JsonNode created = paths.path(path).at("/post/responses/201");
            assertEquals("string", created.at("/headers/Location/schema/type").asString(), path);
            assertFalse(created.at("/content/application~1json/schema").isMissingNode(), path);
        }
        assertFalse(paths.path("/api/auth/register").at("/post/responses/201/content/application~1json/schema")
                .isMissingNode());
        assertFalse(paths.path("/api/model-card").at("/get/responses/200/content/text~1plain/schema").isMissingNode());
        assertTrue(paths.path("/api/analyses/{id}").at("/delete/responses/204/content").isMissingNode());
        assertTrue(paths.path("/api/users/{id}").at("/delete/responses/204/content").isMissingNode());

        JsonNode predict = paths.path("/api/predict").path("post");
        assertEquals("#/components/schemas/CreatedPredictionResponse",
                predict.at("/responses/201/content/application~1json/schema/$ref").asString());
        assertEquals("#/components/schemas/AccidentRequest",
                predict.at("/requestBody/content/application~1json/schema/$ref").asString());
        assertEquals("#/components/responses/InvalidAccident", predict.at("/responses/400/$ref").asString());
        assertEquals("br", docs.at("/components/responses/InvalidAccident/content/application~1problem+json"
                + "/example/errors/0/field").asString());
        JsonNode createdSchema = docs.at("/components/schemas/CreatedPredictionResponse");
        assertFalse(createdSchema.at("/properties/probability").isMissingNode());
        assertFalse(createdSchema.at("/properties/id").isMissingNode());
        assertFalse(createdSchema.at("/example/explanation").isMissingNode());
    }

    @Test
    void authenticatesAndEnforcesUserManagementPermissions() throws Exception {
        var account = register("operator@example.com");
        String token = login("operator@example.com", TEST_PASSWORD);
        long id = account.get("user").get("id").asLong();
        mvc.perform(json(post("/api/auth/register"), registration("operator@example.com")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.detail").exists());
        mvc.perform(json(post("/api/auth/login"), credentials("operator@example.com", "incorrect")))
                .andExpect(status().isUnauthorized());
        mvc.perform(auth(get("/api/users/me"), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("operator@example.com"));
        mvc.perform(auth(get("/api/users/{id}", id), token)).andExpect(status().isOk());
        mvc.perform(auth(json(put("/api/users/{id}", id), "{\"name\":\"Novo nome\"}"), token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Novo nome"));
        mvc.perform(auth(get("/api/users"), token)).andExpect(status().isForbidden());
        mvc.perform(auth(delete("/api/users/{id}", id), token)).andExpect(status().isForbidden());

        String admin = login("admin@example.com", TEST_PASSWORD);
        mvc.perform(auth(get("/api/users"), admin)).andExpect(status().isOk());
        mvc.perform(auth(delete("/api/users/{id}", id), admin)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/users/me"), token)).andExpect(status().isUnauthorized());
    }

    @Test
    void preservesPredictionHistoryAcrossUpdatesAndDeletion() throws Exception {
        JsonNode ownerAccount = register("owner@example.com");
        String owner = ownerAccount.get("token").asText();
        String other = register("other@example.com").get("token").asText();
        String admin = login("admin@example.com", TEST_PASSWORD);
        long ownerId = ownerAccount.get("user").get("id").asLong();
        long id = body(mvc.perform(auth(json(post("/api/analyses"), CASE), owner))
                .andExpect(status().isCreated()).andExpect(header().exists(HttpHeaders.LOCATION))
                .andReturn()).get("id").asLong();

        mvc.perform(auth(get("/api/analyses"), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id));
        mvc.perform(auth(get("/api/analyses/{id}", id), other)).andExpect(status().isNotFound());
        mvc.perform(auth(get("/api/analyses/{id}", id), admin)).andExpect(status().isOk());
        mvc.perform(auth(post("/api/analyses/{id}/predictions", id), other)).andExpect(status().isNotFound());
        MvcResult firstResponse = mvc.perform(auth(post("/api/analyses/{id}/predictions", id), owner))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.analysisId").value(id))
                .andExpect(jsonPath("$.request.hora").value(1))
                .andExpect(jsonPath("$.result.explanation.top_factors[0].feature").value("tipo_veiculo"))
                .andReturn();
        long first = body(firstResponse).get("id").asLong();
        assertEquals("/api/predictions/" + first, firstResponse.getResponse().getHeader(HttpHeaders.LOCATION));

        String updated = CASE.replace("\"hora\":1", "\"hora\":2");
        mvc.perform(auth(json(put("/api/analyses/{id}", id), updated), owner))
                .andExpect(status().isOk()).andExpect(jsonPath("$.request.hora").value(2));
        mvc.perform(auth(post("/api/analyses/{id}/predictions", id), owner))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.request.hora").value(2));
        mvc.perform(auth(get("/api/analyses/{id}/predictions", id), admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(auth(get("/api/predictions/{id}", first), other)).andExpect(status().isNotFound());
        mvc.perform(auth(post("/api/predictions/{id}/review", first), other)).andExpect(status().isNotFound());
        String requested = body(mvc.perform(auth(post("/api/predictions/{id}/review", first), owner))
                .andExpect(status().isOk()).andExpect(jsonPath("$.reviewRequestedAt").isString())
                .andReturn()).get("reviewRequestedAt").asText();
        mvc.perform(auth(post("/api/predictions/{id}/review", first), owner))
                .andExpect(status().isOk()).andExpect(jsonPath("$.reviewRequestedAt").value(requested));

        mvc.perform(auth(delete("/api/analyses/{id}", id), owner)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/analyses/{id}", id), owner)).andExpect(status().isNotFound());
        mvc.perform(auth(get("/api/predictions/{id}", first), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.request.hora").value(1));
        mvc.perform(auth(get("/api/predictions").param("risk", "alto")
                        .param("userId", String.valueOf(ownerId)).param("from", "2000-01-01T00:00:00Z")
                        .param("to", "2100-01-01T00:00:00Z"), admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(auth(get("/api/predictions").param("userId", String.valueOf(ownerId)), other))
                .andExpect(status().isForbidden());
    }

    @Test
    void supportsOneStepPredictionAndRejectsInvalidOrUnavailableModelRequests() throws Exception {
        String token = register("predict@example.com").get("token").asText();
        mvc.perform(json(post("/api/predict"), CASE)).andExpect(status().isUnauthorized());
        mvc.perform(auth(json(post("/api/predict"), CASE.replace("\"hora\":1", "\"hora\":24")), token))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("hora"));
        mvc.perform(auth(json(post("/api/predict"), CASE.replace("\"hora\":1", "\"hora\":1.5")), token))
                .andExpect(status().isBadRequest());
        MvcResult created = mvc.perform(auth(json(post("/api/predict"), CASE), token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.probability").value(0.45))
                .andExpect(jsonPath("$.risk").value("alto"))
                .andExpect(jsonPath("$.model_version").value("1.0.0"))
                .andExpect(jsonPath("$.explanation.top_factors[0].feature").value("tipo_veiculo"))
                .andReturn();
        long id = body(created).get("id").asLong();
        String location = created.getResponse().getHeader(HttpHeaders.LOCATION);
        assertEquals("/api/predictions/" + id, location);
        mvc.perform(auth(get(location), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.analysisId").isNumber())
                .andExpect(jsonPath("$.result.probability").value(0.45));
        assertEquals("Automóvel", model.predictionPayload.path("tipo_veiculo").asString());
        assertEquals(1, model.predictionPayload.path("hora").asInt());
        mvc.perform(auth(get("/api/predictions"), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].analysisId").isNumber());
        model.response = null;
        mvc.perform(auth(json(post("/api/predict"), CASE), token)).andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.detail").exists());
        model.predictionStatus = 503;
        mvc.perform(auth(json(post("/api/predict"), CASE), token)).andExpect(status().isBadGateway());
        model.unavailable = true;
        mvc.perform(auth(json(post("/api/predict"), CASE), token)).andExpect(status().isBadGateway());
        mvc.perform(auth(get("/api/analyses"), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(auth(get("/api/predictions"), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void rejectsUnknownCategoriesBeforeModelAndAcceptsOfficialAndOptionalValues() throws Exception {
        String token = register("catalog@example.com").get("token").asString();
        for (String field : List.of("tipo_envolvido", "tipo_veiculo", "tipo_acidente", "br", "dia_semana",
                "fase_dia", "condicao_metereologica", "tipo_pista", "uso_solo", "faixa_etaria")) {
            var invalid = mapper.readTree(CASE).asObject();
            invalid.put(field, field.equals("br") ? "BR-999" : "Categoria inventada");
            mvc.perform(auth(json(post("/api/predict"), mapper.writeValueAsString(invalid)), token))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.errors[0].field").value(field))
                    .andExpect(jsonPath("$.errors[0].message").value("Valor fora do catálogo."));
        }
        assertEquals(0, model.predictionCalls);
        mvc.perform(auth(get("/api/analyses"), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        String invalid = CASE.replace("BR-316", "BR-999");
        mvc.perform(auth(json(post("/api/analyses"), invalid), token)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("br"));

        var official = mapper.readTree(CASE).asObject();
        for (String field : List.of("br", "tipo_acidente", "tipo_veiculo", "condicao_metereologica")) {
            official.put(field, "Outros");
        }
        mvc.perform(auth(json(post("/api/predict"), mapper.writeValueAsString(official)), token))
                .andExpect(status().isCreated());
        assertEquals("Outros", model.predictionPayload.path("tipo_veiculo").asString());

        var optional = mapper.readTree(CASE).asObject();
        optional.remove(List.of("tipo_veiculo", "faixa_etaria", "idade_veiculo"));
        optional.putNull("condicao_metereologica");
        var analysis = body(mvc.perform(auth(json(post("/api/analyses"), mapper.writeValueAsString(optional)), token))
                .andExpect(status().isCreated()).andReturn());
        long analysisId = analysis.path("id").asLong();
        mvc.perform(auth(json(put("/api/analyses/{id}", analysisId), invalid), token))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("br"));
        mvc.perform(auth(post("/api/analyses/{id}/predictions", analysisId), token))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.request.br").value("BR-316"));
        assertEquals(2, model.predictionCalls);
    }

    @Test
    void readsStoredCategoriesThatAreNoLongerAccepted() throws Exception {
        String token = register("legacy@example.com").get("token").asString();
        var created = body(mvc.perform(auth(json(post("/api/predict"), CASE), token))
                .andExpect(status().isCreated()).andReturn());
        long id = created.path("id").asLong();
        var prediction = body(mvc.perform(auth(get("/api/predictions/{id}", id), token))
                .andExpect(status().isOk()).andReturn());
        long analysisId = prediction.path("analysisId").asLong();
        String legacy = CASE.replace("BR-316", "BR-999");
        jdbc.update("update analyses set request_data = ? where id = ?", legacy, analysisId);
        jdbc.update("update predictions set request_data = ? where id = ?", legacy, id);

        mvc.perform(auth(get("/api/analyses/{id}", analysisId), token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.request.br").value("BR-999"));
        mvc.perform(auth(get("/api/analyses/{id}/predictions", analysisId), token))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].request.br").value("BR-999"));
        mvc.perform(auth(get("/api/predictions/{id}", id), token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.result.probability").value(0.45));
        mvc.perform(auth(post("/api/analyses/{id}/predictions", analysisId), token))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("br"));
        assertEquals(1, model.predictionCalls);
    }

    private void assertResponses(JsonNode paths, String path, String method, String... codes) {
        var actual = new HashSet<String>();
        paths.path(path).path(method).path("responses").propertyNames().forEach(actual::add);
        assertEquals(Set.of(codes), actual, method + " " + path);
    }

    @Test
    void rejectsIncoherentCombinations() throws Exception {
        String token = register("coherence@example.com").get("token").asText();
        mvc.perform(auth(json(post("/api/predict"), CASE.replace("\"hora\":1", "\"hora\":23")
                        .replace("Plena Noite", "Amanhecer")), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("faseDiaCoerenteComHora"));
        mvc.perform(auth(json(post("/api/predict"), CASE.replace("Condutor", "Pedestre")
                        .replace("\"idade_veiculo\":28", "\"idade_veiculo\":null")), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("veiculoCoerenteComEnvolvido"));
        mvc.perform(auth(json(post("/api/predict"), CASE.replace("Automóvel", "Sem veículo")
                        .replace("\"idade_veiculo\":28", "\"idade_veiculo\":null")), token))
                .andExpect(status().isBadRequest());
        mvc.perform(auth(json(post("/api/predict"), CASE.replace("Condutor", "Pedestre")
                        .replace("Automóvel", "Sem veículo").replace("\"idade_veiculo\":28", "\"idade_veiculo\":null")), token))
                .andExpect(status().isCreated());
        for (String valid : new String[] {"3|Amanhecer", "18|Pleno dia", "19|Anoitecer", "17|Plena Noite", "5|Plena Noite"}) {
            String[] parts = valid.split("\\|");
            mvc.perform(auth(json(post("/api/predict"), CASE.replace("\"hora\":1", "\"hora\":" + parts[0])
                            .replace("Plena Noite", parts[1])), token))
                    .andExpect(status().isCreated());
        }

        String walking = CASE.replace("Condutor", "Pedestre").replace("Automóvel", "Sem veículo");
        rejects(token, walking, "idadeVeiculoCoerente");
        rejects(token, CASE.replace("Nublado", "Sol"), "climaCoerenteComFase");
        rejects(token, CASE.replace("\"tracado_reta\":1", "\"tracado_reta\":0"), "tracadoInformado");
        rejects(token, CASE.replace("\"tracado_curva\":0", "\"tracado_curva\":1"), "tracadoCoerente");
        rejects(token, CASE.replace("\"tracado_aclive\":0", "\"tracado_aclive\":1")
                .replace("\"tracado_declive\":0", "\"tracado_declive\":1"), "tracadoCoerente");
        rejects(token, CASE.replace("\"idade_veiculo\":28", "\"idade_veiculo\":77"), "idade_veiculo");
        rejects(token, CASE.replace("\"trecho_km\":410", "\"trecho_km\":660"), "trecho_km");
        rejects(token, CASE.replace("\"trecho_km\":410", "\"trecho_km\":-1"), "trecho_km");

        mvc.perform(auth(json(post("/api/predict"), CASE.replace("\"trecho_km\":410", "\"trecho_km\":339.1")
                        .replace("Nublado", "Sol").replace("\"hora\":1", "\"hora\":17")
                        .replace("Plena Noite", "Anoitecer")), token))
                .andExpect(status().isCreated());
        assertEquals(330.0, model.predictionPayload.path("trecho_km").asDouble());
        mvc.perform(auth(get("/api/predictions"), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].request.trecho_km").value(330.0));
    }

    private void rejects(String token, String body, String field) throws Exception {
        mvc.perform(auth(json(post("/api/predict"), body), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(1))
                .andExpect(jsonPath("$.errors[0].field").value(field));
    }

    private JsonNode register(String email) throws Exception {
        return body(mvc.perform(json(post("/api/auth/register"), registration(email)))
                .andExpect(status().isCreated()).andReturn());
    }

    private String login(String email, String password) throws Exception {
        return body(mvc.perform(json(post("/api/auth/login"), credentials(email, password)))
                .andExpect(status().isOk()).andReturn()).get("token").asText();
    }

    private String registration(String email) {
        return mapper.writeValueAsString(Map.of("name", "Operador", "email", email, "password", TEST_PASSWORD));
    }

    private String credentials(String email, String password) {
        return mapper.writeValueAsString(Map.of("email", email, "password", password));
    }

    private JsonNode body(MvcResult result) throws Exception {
        return mapper.readTree(result.getResponse().getContentAsByteArray());
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    @TestConfiguration
    static class ModelFixture {
        @Bean
        StubModel stubModel(JsonMapper mapper) {
            return new StubModel(mapper);
        }
    }

    static class StubModel implements Client {
        private final JsonMapper mapper;
        private AccidentResponse response;
        private boolean unavailable;
        private int predictionStatus;
        private int predictionCalls;
        private JsonNode predictionPayload;

        StubModel(JsonMapper mapper) {
            this.mapper = mapper;
        }

        @Override
        public Response execute(Request request, Request.Options options) throws IOException {
            if (unavailable) {
                throw new IOException("offline");
            }
            URI uri = URI.create(request.url());
            assertEquals("model.test:8765", uri.getAuthority());
            assertEquals(5000, options.connectTimeoutMillis());
            assertEquals(120000, options.readTimeoutMillis());

            return switch (request.httpMethod().name() + " " + uri.getPath()) {
                case "GET /health" -> json(request, 200, Map.of("status", "ok", "model_version", "1.0.0"));
                case "GET /model" -> json(request, 200, Map.of("versao_modelo", "1.0.0"));
                case "GET /model-card" -> reply(request, 200, "text/plain; charset=utf-8",
                        "# Model card".getBytes(StandardCharsets.UTF_8));
                case "POST /predict" -> {
                    predictionCalls++;
                    predictionPayload = mapper.readTree(request.body());
                    yield json(request, predictionStatus, response);
                }
                default -> throw new AssertionError("Unexpected request to the model: " + request);
            };
        }

        private Response json(Request request, int status, Object value) {
            return reply(request, status, MediaType.APPLICATION_JSON_VALUE, mapper.writeValueAsBytes(value));
        }

        private Response reply(Request request, int status, String contentType, byte[] body) {
            return Response.builder().request(request).status(status).reason("")
                    .headers(Map.of(HttpHeaders.CONTENT_TYPE, List.of(contentType))).body(body).build();
        }
    }
}
