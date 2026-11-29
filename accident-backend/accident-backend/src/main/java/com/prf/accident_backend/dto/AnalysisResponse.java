package com.prf.accident_backend.dto;

import java.time.Instant;

public record AnalysisResponse(
        Long id,
        Long userId,
        AccidentRequest request,
        Instant createdAt
) {
}
