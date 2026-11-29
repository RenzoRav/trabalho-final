import json
import os
from pathlib import Path

import joblib
import pandas as pd
from fastapi import FastAPI
from fastapi.responses import PlainTextResponse

from explanation import explain_prediction
from schemas import AccidentInput, PredictionResponse

ROOT = Path(__file__).resolve().parents[1]
MODEL_PATH = Path(os.getenv("MODEL_PATH", ROOT / "models" / "best_model.joblib"))
CONFIG_PATH = Path(os.getenv("OPERATING_CONFIG_PATH", ROOT / "models" / "operating_config.json"))
METADATA_PATH = Path(os.getenv("MODEL_METADATA_PATH", ROOT / "models" / "metadata.json"))
BACKGROUND_PATH = Path(os.getenv("SHAP_BACKGROUND_PATH", ROOT / "models" / "shap" / "background.joblib"))
MODEL_CARD_PATH = Path(os.getenv("MODEL_CARD_PATH", ROOT / "docs" / "MODELCARD.md"))

model = joblib.load(MODEL_PATH)
config = json.loads(CONFIG_PATH.read_text(encoding="utf-8"))
metadata = json.loads(METADATA_PATH.read_text(encoding="utf-8"))
background = joblib.load(BACKGROUND_PATH) if BACKGROUND_PATH.is_file() else None

app = FastAPI(
    title="API de gravidade de sinistros PRF",
    version=metadata["versao_modelo"],
    description="Triagem de apoio ao despacho com probabilidade, faixa de risco e explicação local.",
)


def risk_band(probability):
    if probability < config["limiar_medio"]:
        return "baixo"
    if probability < config["limiar_alto"]:
        return "medio"
    return "alto"


@app.get("/health")
def health():
    return {
        "status": "ok",
        "model_version": metadata["versao_modelo"],
        "model_name": metadata["modelo_vencedor"],
    }


@app.get("/model")
def model_information():
    return {**metadata, "input_features": list(model.feature_names_in_)}


@app.get("/model-card", response_class=PlainTextResponse)
def model_card():
    return MODEL_CARD_PATH.read_text(encoding="utf-8")


@app.post("/predict", response_model=PredictionResponse)
def predict(payload: AccidentInput):
    frame = pd.DataFrame([payload.model_dump()])
    frame = frame[list(model.feature_names_in_)]
    probability = float(model.predict_proba(frame)[0, 1])
    predicted_class = int(probability >= config["limiar_alto"])
    explanation = explain_prediction(model, frame, background=background)

    return {
        "model_version": metadata["versao_modelo"],
        "model_name": metadata["modelo_vencedor"],
        "probability": probability,
        "predicted_class": predicted_class,
        "predicted_label": "grave_ou_obito" if predicted_class else "ileso_ou_leve",
        "risk": risk_band(probability),
        "medium_threshold": config["limiar_medio"],
        "high_threshold": config["limiar_alto"],
        "explanation": explanation,
    }
