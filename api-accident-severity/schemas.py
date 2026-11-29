from typing import Annotated, Literal

from pydantic import BaseModel, ConfigDict, Field, StringConstraints

Category = Annotated[str, StringConstraints(min_length=1, max_length=120, pattern=r"\S")]
Weekday = Literal[
    "segunda-feira", "terça-feira", "quarta-feira", "quinta-feira", "sexta-feira", "sábado", "domingo"
]


class AccidentInput(BaseModel):
    model_config = ConfigDict(extra="forbid", allow_inf_nan=False, strict=True)

    tipo_envolvido: Category
    tipo_veiculo: Category | None = None
    tipo_acidente: Category
    br: str = Field(pattern=r"^(BR-[0-9]{1,3}|Outros)$")
    dia_semana: Weekday
    fase_dia: Category
    condicao_metereologica: Category | None = None
    tipo_pista: Category
    uso_solo: Category
    faixa_etaria: Literal["0-17", "18-29", "30-44", "45-59", "60+"] | None = None
    hora: int = Field(ge=0, le=23)
    trecho_km: float = Field(ge=0)
    idade_veiculo: float | None = Field(default=None, ge=0)
    tracado_aclive: int = Field(ge=0, le=1)
    tracado_curva: int = Field(ge=0, le=1)
    tracado_declive: int = Field(ge=0, le=1)
    tracado_em_obras: int = Field(ge=0, le=1)
    tracado_intersecao_de_vias: int = Field(ge=0, le=1)
    tracado_ponte: int = Field(ge=0, le=1)
    tracado_reta: int = Field(ge=0, le=1)
    tracado_retorno_regulamentado: int = Field(ge=0, le=1)
    tracado_rotatoria: int = Field(ge=0, le=1)
    tracado_viaduto: int = Field(ge=0, le=1)
    tracado_outros: int = Field(ge=0, le=1)


class Contribution(BaseModel):
    feature: str
    contribution: float
    direction: Literal["aumenta", "reduz"]


class LocalExplanation(BaseModel):
    method: Literal["TreeSHAP", "PermutationSHAP"]
    base_value: float
    top_factors: list[Contribution]


class PredictionResponse(BaseModel):
    model_version: str
    model_name: str
    probability: float
    predicted_class: int
    predicted_label: Literal["ileso_ou_leve", "grave_ou_obito"]
    risk: Literal["baixo", "medio", "alto"]
    medium_threshold: float
    high_threshold: float
    explanation: LocalExplanation
