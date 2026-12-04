import json
from pathlib import Path
from typing import Literal

from pydantic import BaseModel, ConfigDict, Field

METADATA = Path(__file__).resolve().parents[1] / "data_processed" / "metadados.json"
CATEGORIES = json.loads(METADATA.read_text(encoding="utf-8"))["features_categoricas"]


class AccidentInput(BaseModel):
    model_config = ConfigDict(extra="forbid", allow_inf_nan=False, strict=True)

    tipo_envolvido: Literal[*CATEGORIES["tipo_envolvido"]]
    tipo_veiculo: Literal[*CATEGORIES["tipo_veiculo"]] | None = None
    tipo_acidente: Literal[*CATEGORIES["tipo_acidente"]]
    br: Literal[*CATEGORIES["br"]]
    dia_semana: Literal[*CATEGORIES["dia_semana"]]
    fase_dia: Literal[*CATEGORIES["fase_dia"]]
    condicao_metereologica: Literal[*CATEGORIES["condicao_metereologica"]] | None = None
    tipo_pista: Literal[*CATEGORIES["tipo_pista"]]
    uso_solo: Literal[*CATEGORIES["uso_solo"]]
    faixa_etaria: Literal[*CATEGORIES["faixa_etaria"]] | None = None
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
