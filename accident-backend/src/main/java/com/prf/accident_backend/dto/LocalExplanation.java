package com.prf.accident_backend.dto;

import java.util.List;

public record LocalExplanation(

        String method,
        Double base_value,
        List<Contribution> top_factors

) {
}