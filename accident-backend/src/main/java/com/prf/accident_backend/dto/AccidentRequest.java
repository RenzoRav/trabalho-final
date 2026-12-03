package com.prf.accident_backend.dto;

import java.util.stream.Stream;

import com.fasterxml.jackson.annotation.JsonIgnore;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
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

        @NotNull @PositiveOrZero @DecimalMax(value = "660", inclusive = false)
        Double trecho_km,

        @PositiveOrZero @DecimalMax("76")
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
    /** Guarda só o início do trecho de 10 km, como na ETL (339,1 vira 330). */
    public AccidentRequest {
        if (trecho_km != null && Double.isFinite(trecho_km)) {
            trecho_km = Math.floor(trecho_km / 10) * 10;
        }
    }

    @JsonIgnore
    @AssertTrue(message = "trecho_km e idade_veiculo devem ser números finitos.")
    public boolean isNumericalInputFinite() {
        return (trecho_km == null || Double.isFinite(trecho_km))
                && (idade_veiculo == null || Double.isFinite(idade_veiculo));
    }

    @JsonIgnore
    @AssertTrue(message = "a fase do dia não combina com a hora informada.")
    public boolean isFaseDiaCoerenteComHora() {
        if (hora == null || fase_dia == null) {
            return true;
        }
        return switch (fase_dia) {
            case "Amanhecer" -> hora >= 3 && hora <= 7;
            case "Pleno dia" -> hora >= 5 && hora <= 18;
            case "Anoitecer" -> hora >= 16 && hora <= 19;
            case "Plena Noite" -> hora >= 17 || hora <= 5;
            default -> true;
        };
    }

    @JsonIgnore
    @AssertTrue(message = "pedestre e cavaleiro usam \"Sem veículo\"; condutor e passageiro precisam de um veículo.")
    public boolean isVeiculoCoerenteComEnvolvido() {
        if (tipo_envolvido == null || tipo_veiculo == null) {
            return true;
        }
        boolean semVeiculo = tipo_veiculo.equals("Sem veículo");
        return switch (tipo_envolvido) {
            case "Pedestre", "Cavaleiro" -> semVeiculo;
            case "Condutor", "Passageiro" -> !semVeiculo;
            default -> true;
        };
    }

    @JsonIgnore
    @AssertTrue(message = "quem está sem veículo não pode ter idade do veículo.")
    public boolean isIdadeVeiculoCoerente() {
        boolean semVeiculo = "Sem veículo".equals(tipo_veiculo)
                || "Pedestre".equals(tipo_envolvido) || "Cavaleiro".equals(tipo_envolvido);
        return idade_veiculo == null || !semVeiculo;
    }

    @JsonIgnore
    @AssertTrue(message = "a condição \"Sol\" não combina com Plena Noite; use \"Céu Claro\".")
    public boolean isClimaCoerenteComFase() {
        return !("Sol".equals(condicao_metereologica) && "Plena Noite".equals(fase_dia));
    }

    @JsonIgnore
    @AssertTrue(message = "marque ao menos um traçado da via.")
    public boolean isTracadoInformado() {
        return Stream.of(tracado_aclive, tracado_curva, tracado_declive, tracado_em_obras,
                        tracado_intersecao_de_vias, tracado_ponte, tracado_reta, tracado_retorno_regulamentado,
                        tracado_rotatoria, tracado_viaduto, tracado_outros)
                .anyMatch(valor -> valor == null || valor != 0);
    }

    @JsonIgnore
    @AssertTrue(message = "a via não pode ser reta e curva, nem subida e descida, ao mesmo tempo.")
    public boolean isTracadoCoerente() {
        return !(marcado(tracado_reta) && marcado(tracado_curva))
                && !(marcado(tracado_aclive) && marcado(tracado_declive));
    }

    private static boolean marcado(Integer valor) {
        return valor != null && valor == 1;
    }
}
