package com.prf.accident_backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.prf.accident_backend.dto.AccidentRequest;
import com.prf.accident_backend.service.AccidentService;

import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:fastapi_smoke;MODE=PostgreSQL",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
@EnabledIfEnvironmentVariable(named = "RUN_FASTAPI_SMOKE", matches = "true")
class FastApiSmokeTests {
    @Autowired AccidentService service;
    @Autowired JsonMapper mapper;

    @Test
    void readsMetadataAndPredictsThroughTheRunningFastApi() {
        assertEquals("svc", service.health().get("model_name"));
        assertEquals("svc", service.getModel().get("modelo_vencedor"));
        assertFalse(service.getModelCard().isBlank());
        var input = mapper.readValue("""
            {
              "tipo_envolvido":"Condutor", "tipo_veiculo":"Automóvel",
              "tipo_acidente":"Colisão traseira", "br":"BR-316", "dia_semana":"sábado",
              "fase_dia":"Plena Noite", "condicao_metereologica":"Nublado",
              "tipo_pista":"Simples", "uso_solo":"Sim", "faixa_etaria":"45-59",
              "hora":1, "trecho_km":410, "idade_veiculo":28,
              "tracado_aclive":0, "tracado_curva":0, "tracado_declive":0,
              "tracado_em_obras":0, "tracado_intersecao_de_vias":0, "tracado_ponte":0,
              "tracado_reta":1, "tracado_retorno_regulamentado":0, "tracado_rotatoria":0,
              "tracado_viaduto":0, "tracado_outros":0
            }
            """, AccidentRequest.class);
        var prediction = service.predict(input);
        assertEquals("svc", prediction.model_name());
        assertEquals("medio", prediction.risk());
        assertEquals(0.11996905969465448, prediction.probability(), 0.0001);
        assertEquals(5, prediction.explanation().top_factors().size());
    }
}
