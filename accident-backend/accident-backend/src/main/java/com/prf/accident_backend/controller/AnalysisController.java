package com.prf.accident_backend.controller;

import java.net.URI;
import java.security.Principal;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.prf.accident_backend.dto.AccidentRequest;
import com.prf.accident_backend.dto.AnalysisResponse;
import com.prf.accident_backend.dto.PredictionResponse;
import com.prf.accident_backend.service.AnalysisService;
import com.prf.accident_backend.service.PredictionService;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/analyses")
@RequiredArgsConstructor
public class AnalysisController {
    private final AnalysisService analyses;
    private final PredictionService predictions;

    @PostMapping
    @Operation(summary = "Cadastra um caso para análise")
    public ResponseEntity<AnalysisResponse> create(@Valid @RequestBody AccidentRequest request,
            Principal principal) {
        AnalysisResponse analysis = analyses.create(principal.getName(), request);
        return ResponseEntity.created(URI.create("/api/analyses/" + analysis.id())).body(analysis);
    }

    @GetMapping
    @Operation(summary = "Lista os casos ativos acessíveis ao usuário")
    public List<AnalysisResponse> findAll(Principal principal) {
        return analyses.findAll(principal.getName());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulta um caso ativo")
    public AnalysisResponse findById(@PathVariable Long id, Principal principal) {
        return analyses.findById(id, principal.getName());
    }

    @PutMapping("/{id}")
    @Operation(summary = "Atualiza os dados de um caso do usuário")
    public AnalysisResponse update(@PathVariable Long id, @Valid @RequestBody AccidentRequest request,
            Principal principal) {
        return analyses.update(id, principal.getName(), request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Exclui logicamente um caso do usuário")
    public ResponseEntity<Void> delete(@PathVariable Long id, Principal principal) {
        analyses.delete(id, principal.getName());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/predictions")
    @Operation(summary = "Executa e registra uma nova predição para o caso")
    public ResponseEntity<PredictionResponse> predict(@PathVariable Long id, Principal principal) {
        PredictionResponse prediction = predictions.predictForAnalysis(id, principal.getName());
        return ResponseEntity.created(URI.create("/api/predictions/" + prediction.id())).body(prediction);
    }

    @GetMapping("/{id}/predictions")
    @Operation(summary = "Lista o histórico de predições de um caso ativo")
    public List<PredictionResponse> history(@PathVariable Long id, Principal principal) {
        return predictions.findByAnalysis(id, principal.getName());
    }
}
