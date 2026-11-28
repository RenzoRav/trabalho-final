#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

VENV_DIR="${VENV_DIR:-.venv}"
REQUIREMENTS_FILE="${REQUIREMENTS_FILE:-requirements.txt}"
HOST="${HOST:-127.0.0.1}"
PORT="${PORT:-8000}"

if [[ -n "${PYTHON:-}" ]]; then
    candidates=("$PYTHON")
else
    candidates=(python3.12 python3.13 python python3)
fi

BASE_PYTHON=""
for candidate in "${candidates[@]}"; do
    if command -v "$candidate" >/dev/null 2>&1 \
        && "$candidate" -c 'import sys; raise SystemExit(sys.version_info < (3, 12))'; then
        BASE_PYTHON="$(command -v "$candidate")"
        break
    fi
done

if [[ -z "$BASE_PYTHON" ]]; then
    printf 'Erro: Python 3.12 ou superior é necessário.\n' >&2
    exit 1
fi

if [[ ! -x "$VENV_DIR/bin/python" ]]; then
    printf 'Criando ambiente virtual em %s...\n' "$VENV_DIR"
    "$BASE_PYTHON" -m venv "$VENV_DIR"
fi

PYTHON_BIN="$VENV_DIR/bin/python"
STAMP_FILE="$VENV_DIR/.requirements.sha256"

requirements_hash() {
    "$PYTHON_BIN" -c \
        'import hashlib, pathlib, sys; print(hashlib.sha256(pathlib.Path(sys.argv[1]).read_bytes()).hexdigest())' \
        "$REQUIREMENTS_FILE"
}

dependencies_available() {
    "$PYTHON_BIN" - <<'PY' >/dev/null 2>&1
import fastapi
import joblib
import pandas
import pydantic
import shap
import sklearn
import uvicorn
PY
}

CURRENT_HASH="$(requirements_hash)"
STORED_HASH=""
if [[ -f "$STAMP_FILE" ]]; then
    STORED_HASH="$(<"$STAMP_FILE")"
fi

if ! dependencies_available || [[ "$CURRENT_HASH" != "$STORED_HASH" ]]; then
    printf 'Instalando ou atualizando dependências...\n'
    "$PYTHON_BIN" -m pip install --upgrade pip
    "$PYTHON_BIN" -m pip install -r "$REQUIREMENTS_FILE"
    printf '%s\n' "$CURRENT_HASH" > "$STAMP_FILE"
else
    printf 'Dependências já instaladas.\n'
fi

required_files=(
    "models/best_model.joblib"
    "models/operating_config.json"
    "models/metadata.json"
    "models/shap/background.joblib"
    "docs/MODELCARD.md"
)
for file in "${required_files[@]}"; do
    if [[ ! -f "$file" ]]; then
        printf 'Erro: artefato obrigatório não encontrado: %s\n' "$file" >&2
        exit 1
    fi
done

uvicorn_args=(
    app:app
    --app-dir api-accident-severity
    --host "$HOST"
    --port "$PORT"
)
if [[ "${RELOAD:-0}" == "1" ]]; then
    uvicorn_args+=(--reload)
fi

printf 'Iniciando API em http://%s:%s\n' "$HOST" "$PORT"
exec "$PYTHON_BIN" -m uvicorn "${uvicorn_args[@]}"
