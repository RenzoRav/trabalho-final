package com.prf.accident_backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;

public record AccidentRequest(

        @NotBlank
        String tipo_envolvido,

        String tipo_veiculo,

        @NotBlank
        String tipo_acidente,

        @NotBlank
        String br,

        @NotBlank
        String dia_semana,

        @NotBlank
        String fase_dia,

        String condicao_metereologica,

        @NotBlank
        String tipo_pista,

        @NotBlank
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
}