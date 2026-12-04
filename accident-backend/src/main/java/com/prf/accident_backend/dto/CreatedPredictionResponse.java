package com.prf.accident_backend.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(example = """
        {
          "id": 42, "model_version": "1.0.0", "model_name": "svc",
          "probability": 0.45, "predicted_class": 1, "predicted_label": "grave_ou_obito",
          "risk": "alto", "medium_threshold": 0.0615, "high_threshold": 0.1224,
          "explanation": {
            "method": "PermutationSHAP", "base_value": 0.21,
            "top_factors": [{"feature": "tipo_veiculo", "contribution": 0.24, "direction": "aumenta"}]
          }
        }
        """)
public record CreatedPredictionResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Long id,
        @JsonUnwrapped AccidentResponse result) {
}
