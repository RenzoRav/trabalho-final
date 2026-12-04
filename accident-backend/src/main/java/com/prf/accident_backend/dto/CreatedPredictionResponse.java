package com.prf.accident_backend.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

public record CreatedPredictionResponse(Long id, @JsonUnwrapped AccidentResponse result) {
}
