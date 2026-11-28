package com.prf.accident_backend.dto;

public record AccidentResponse(

        String model_version,
        String model_name,
        Double probability,
        Integer predicted_class,
        String predicted_label,
        String risk,
        Double medium_threshold,
        Double high_threshold,
        LocalExplanation explanation

) {
}