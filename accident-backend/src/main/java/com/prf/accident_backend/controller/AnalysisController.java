package com.prf.accident_backend.controller;

import java.net.URI;
import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.prf.accident_backend.dto.AccidentRequest;
import com.prf.accident_backend.dto.AnalysisResponse;
import com.prf.accident_backend.dto.PredictionResponse;
import com.prf.accident_backend.service.AnalysisService;
import com.prf.accident_backend.service.PredictionService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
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
    @ResponseStatus(HttpStatus.CREATED)
    @ApiResponse(responseCode = "201", description = "Análise cadastrada",
            headers = @Header(name = HttpHeaders.LOCATION, description = "URI da análise cadastrada",
                    schema = @Schema(type = "string", example = "/api/analyses/42")),
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = AnalysisResponse.class)))
    @ApiResponse(responseCode = "400", ref = "#/components/responses/InvalidAccident")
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
    @ApiResponse(responseCode = "200", description = "Análise encontrada", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest")
    @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
    public AnalysisResponse findById(@PathVariable Long id, Principal principal) {
        return analyses.findById(id, principal.getName());
    }

    @PutMapping("/{id}")
    @Operation(summary = "Atualiza os dados de um caso do usuário")
    @ApiResponse(responseCode = "200", description = "Análise atualizada", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", ref = "#/components/responses/InvalidAccident")
    @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
    public AnalysisResponse update(@PathVariable Long id, @Valid @RequestBody AccidentRequest request,
            Principal principal) {
        return analyses.update(id, principal.getName(), request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Exclui logicamente um caso do usuário")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @ApiResponse(responseCode = "204", description = "Análise excluída", content = @Content)
    @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest")
    @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
    public ResponseEntity<Void> delete(@PathVariable Long id, Principal principal) {
        analyses.delete(id, principal.getName());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/predictions")
    @Operation(summary = "Executa e registra uma nova predição para o caso")
    @ResponseStatus(HttpStatus.CREATED)
    @ApiResponse(responseCode = "201", description = "Predição registrada",
            headers = @Header(name = HttpHeaders.LOCATION, description = "URI da predição registrada",
                    schema = @Schema(type = "string", example = "/api/predictions/42")),
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = PredictionResponse.class)))
    @ApiResponse(responseCode = "400", ref = "#/components/responses/InvalidAccident")
    @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
    @ApiResponse(responseCode = "502", ref = "#/components/responses/BadGateway")
    public ResponseEntity<PredictionResponse> predict(@PathVariable Long id, Principal principal) {
        PredictionResponse prediction = predictions.predictForAnalysis(id, principal.getName());
        return ResponseEntity.created(URI.create("/api/predictions/" + prediction.id())).body(prediction);
    }

    @GetMapping("/{id}/predictions")
    @Operation(summary = "Lista o histórico de predições de um caso ativo")
    @ApiResponse(responseCode = "200", description = "Histórico da análise", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest")
    @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
    public List<PredictionResponse> history(@PathVariable Long id, Principal principal) {
        return predictions.findByAnalysis(id, principal.getName());
    }
}
