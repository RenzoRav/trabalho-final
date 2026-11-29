package com.prf.accident_backend.controller;

import java.security.Principal;
import java.time.Instant;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.prf.accident_backend.dto.PredictionResponse;
import com.prf.accident_backend.service.PredictionService;

import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/predictions")
@RequiredArgsConstructor
public class PredictionController {
    private final PredictionService predictionService;

    @GetMapping
    @Operation(summary = "Consulta o histórico com filtros opcionais por usuário, risco e período")
    public List<PredictionResponse> findAll(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String risk,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            Principal principal) {
        return predictionService.findAll(principal.getName(), userId, risk, from, to);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulta uma predição registrada")
    public PredictionResponse findById(@PathVariable Long id, Principal principal) {
        return predictionService.findById(id, principal.getName());
    }

    @PostMapping("/{id}/review")
    @Operation(summary = "Solicita revisão humana da própria predição")
    public PredictionResponse requestReview(@PathVariable Long id, Principal principal) {
        return predictionService.requestReview(id, principal.getName());
    }
}
