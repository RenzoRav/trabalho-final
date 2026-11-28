import numpy as np
import pandas as pd
import shap
from sklearn.ensemble import RandomForestClassifier
from sklearn.tree import DecisionTreeClassifier

NOMINAL_COLUMNS = [
    "tipo_envolvido",
    "tipo_veiculo",
    "tipo_acidente",
    "br",
    "dia_semana",
    "fase_dia",
    "condicao_metereologica",
    "tipo_pista",
    "uso_solo",
]


def original_feature(feature):
    if feature.startswith("missingindicator_"):
        return feature.removeprefix("missingindicator_")
    for column in sorted(NOMINAL_COLUMNS, key=len, reverse=True):
        if feature.startswith(f"{column}_"):
            return column
    return feature


def tree_explanation(estimator, transformed):
    explainer = shap.TreeExplainer(estimator)
    raw_values = explainer.shap_values(transformed)
    if isinstance(raw_values, list):
        values = np.asarray(raw_values[1])
    else:
        values = np.asarray(raw_values)
        if values.ndim == 3:
            if values.shape[-1] == 2:
                values = values[:, :, 1]
            elif values.shape[0] == 2:
                values = values[1]
            else:
                raise ValueError(f"Formato SHAP inesperado: {values.shape}")

    expected = np.asarray(explainer.expected_value)
    base_value = expected[1] if expected.size > 1 else expected.item()
    return values, float(base_value), "TreeSHAP"


def permutation_explanation(estimator, transformed, background):
    def score(data):
        return estimator.predict_proba(data)[:, 1]

    mask = shap.maskers.Independent(background)
    explainer = shap.PermutationExplainer(score, mask)
    explanation = explainer(
        transformed,
        max_evals=2 * transformed.shape[1] + 1,
        batch_size=100,
    )
    return (
        np.asarray(explanation.values),
        float(np.asarray(explanation.base_values).reshape(-1)[0]),
        "PermutationSHAP",
    )


def explain_prediction(model, frame, background=None, top_n=5):
    preprocessor = model.named_steps["preprocessamento"]
    estimator = model.named_steps["modelo"]
    transformed = preprocessor.transform(frame)
    feature_names = preprocessor.get_feature_names_out().tolist()

    if isinstance(estimator, (DecisionTreeClassifier, RandomForestClassifier)):
        values, base_value, method = tree_explanation(estimator, transformed)
    else:
        if background is None:
            raise ValueError("O background SHAP é obrigatório para este modelo.")
        values, base_value, method = permutation_explanation(
            estimator,
            transformed,
            background,
        )

    if values.shape != transformed.shape:
        raise ValueError("Os valores SHAP não correspondem às features transformadas.")

    contributions = pd.DataFrame({
        "transformed_feature": feature_names,
        "feature": [original_feature(name) for name in feature_names],
        "contribution": values[0],
    })
    aggregated = contributions.groupby("feature", as_index=False)["contribution"].sum()
    aggregated = aggregated.reindex(
        aggregated["contribution"].abs().sort_values(ascending=False).index
    ).head(top_n)

    factors = [
        {
            "feature": row.feature,
            "contribution": float(row.contribution),
            "direction": "aumenta" if row.contribution >= 0 else "reduz",
        }
        for row in aggregated.itertuples(index=False)
    ]
    return {
        "method": method,
        "base_value": base_value,
        "top_factors": factors,
    }
