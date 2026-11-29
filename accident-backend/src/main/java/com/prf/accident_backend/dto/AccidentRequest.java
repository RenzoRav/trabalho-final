package com.prf.accident_backend.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

@Schema(example = """
        {
          "tipo_envolvido": "Condutor", "tipo_veiculo": "Automóvel",
          "tipo_acidente": "Colisão traseira", "br": "BR-316", "dia_semana": "sábado",
          "fase_dia": "Plena Noite", "condicao_metereologica": "Nublado",
          "tipo_pista": "Simples", "uso_solo": "Sim", "faixa_etaria": "45-59",
          "hora": 1, "trecho_km": 410, "idade_veiculo": 28,
          "tracado_aclive": 0, "tracado_curva": 0, "tracado_declive": 0,
          "tracado_em_obras": 0, "tracado_intersecao_de_vias": 0, "tracado_ponte": 0,
          "tracado_reta": 1, "tracado_retorno_regulamentado": 0,
          "tracado_rotatoria": 0, "tracado_viaduto": 0, "tracado_outros": 0
        }
        """)
public record AccidentRequest(

        @NotBlank @Size(max = 120)
        String tipo_envolvido,

        @Pattern(regexp = "(?s).*\\S.*") @Size(max = 120)
        String tipo_veiculo,

        @NotBlank @Size(max = 120)
        String tipo_acidente,

        @NotBlank @Pattern(regexp = "BR-[0-9]{1,3}|Outros")
        String br,

        @NotBlank @Pattern(regexp = "segunda-feira|terça-feira|quarta-feira|quinta-feira|sexta-feira|sábado|domingo")
        String dia_semana,

        @NotBlank @Size(max = 120)
        String fase_dia,

        @Pattern(regexp = "(?s).*\\S.*") @Size(max = 120)
        String condicao_metereologica,

        @NotBlank @Size(max = 120)
        String tipo_pista,

        @NotBlank @Size(max = 120)
        String uso_solo,

        @Pattern(regexp = "0-17|18-29|30-44|45-59|60\\+")
        String faixa_etaria,

        @NotNull @Min(0) @Max(23)
        Integer hora,

        @NotNull @PositiveOrZero
        Double trecho_km,

        @PositiveOrZero
        Double idade_veiculo,

        @NotNull @Min(0) @Max(1)
        Integer tracado_aclive,

        @NotNull @Min(0) @Max(1)
        Integer tracado_curva,

        @NotNull @Min(0) @Max(1)
        Integer tracado_declive,

        @NotNull @Min(0) @Max(1)
        Integer tracado_em_obras,

        @NotNull @Min(0) @Max(1)
        Integer tracado_intersecao_de_vias,

        @NotNull @Min(0) @Max(1)
        Integer tracado_ponte,

        @NotNull @Min(0) @Max(1)
        Integer tracado_reta,

        @NotNull @Min(0) @Max(1)
        Integer tracado_retorno_regulamentado,

        @NotNull @Min(0) @Max(1)
        Integer tracado_rotatoria,

        @NotNull @Min(0) @Max(1)
        Integer tracado_viaduto,

        @NotNull @Min(0) @Max(1)
        Integer tracado_outros

) {
    @JsonIgnore
    @AssertTrue(message = "trecho_km e idade_veiculo devem ser números finitos.")
    public boolean isNumericalInputFinite() {
        return (trecho_km == null || Double.isFinite(trecho_km))
                && (idade_veiculo == null || Double.isFinite(idade_veiculo));
    }
}
