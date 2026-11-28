from typing import Literal

from pydantic import BaseModel, ConfigDict, Field


class AccidentInput(BaseModel):
    model_config = ConfigDict(extra="forbid")

    tipo_envolvido: str
    tipo_veiculo: str | None = None
    tipo_acidente: str
    br: str
    dia_semana: str
    fase_dia: str
    condicao_metereologica: str | None = None
    tipo_pista: str
    uso_solo: str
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
