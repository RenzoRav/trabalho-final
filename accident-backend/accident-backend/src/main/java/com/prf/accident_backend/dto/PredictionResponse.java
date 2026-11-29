package com.prf.accident_backend.dto;

import java.time.Instant;

public record PredictionResponse(

        Long id,
        Long userId,
        AccidentRequest request,
        AccidentResponse result,
        Instant createdAt,
        Long analysisId,
        Instant reviewRequestedAt

) {
}
