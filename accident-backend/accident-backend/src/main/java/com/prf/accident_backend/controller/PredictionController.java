package com.prf.accident_backend.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.prf.accident_backend.dto.PredictionResponse;
import com.prf.accident_backend.service.PredictionService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/predictions")
@RequiredArgsConstructor
public class PredictionController {

    private final PredictionService predictionService;

    @GetMapping
    public ResponseEntity<List<PredictionResponse>> findAll(
            Principal principal) {

        return ResponseEntity.ok(
                predictionService.findAll(
                        principal.getName()
                )
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<PredictionResponse> findById(
            @PathVariable Long id,
            Principal principal) {

        return ResponseEntity.ok(
                predictionService.findById(
                        id,
                        principal.getName()
                )
        );
    }
}