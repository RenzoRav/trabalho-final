package com.prf.accident_backend.controller;

import java.net.URI;
import java.security.Principal;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.prf.accident_backend.dto.AccidentRequest;
import com.prf.accident_backend.dto.CreatedPredictionResponse;
import com.prf.accident_backend.service.AccidentService;
import com.prf.accident_backend.service.PredictionService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AccidentController {

    private final AccidentService accidentService;
    private final PredictionService predictionService;

    @PostMapping("/predict")
    @Operation(summary = "Cadastra o caso e registra a primeira predição")
    @ResponseStatus(HttpStatus.CREATED)
    @ApiResponse(responseCode = "201", description = "Predição registrada",
            headers = @Header(name = HttpHeaders.LOCATION, description = "URI da predição registrada",
                    schema = @Schema(type = "string", example = "/api/predictions/42")),
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = CreatedPredictionResponse.class)))
    @ApiResponse(responseCode = "400", ref = "#/components/responses/InvalidAccident")
    @ApiResponse(responseCode = "502", ref = "#/components/responses/BadGateway")
    public ResponseEntity<CreatedPredictionResponse> predict(
            @Valid @RequestBody AccidentRequest request,
            Principal principal) {

        CreatedPredictionResponse prediction = predictionService.predict(principal.getName(), request,
                accidentService.predict(request));
        return ResponseEntity.created(URI.create("/api/predictions/" + prediction.id())).body(prediction);
    }

    @GetMapping("/health")
    @ApiResponse(responseCode = "200", description = "Serviço do modelo disponível", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "502", ref = "#/components/responses/BadGateway")
    public ResponseEntity<Map<String, Object>> health() {
        return ResponseEntity.ok(accidentService.health());
    }

    @GetMapping("/model")
    @ApiResponse(responseCode = "200", description = "Metadados do modelo", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "502", ref = "#/components/responses/BadGateway")
    public ResponseEntity<Map<String, Object>> model() {
        return ResponseEntity.ok(accidentService.getModel());
    }

    @GetMapping(value = "/model-card", produces = MediaType.TEXT_PLAIN_VALUE)
    @ApiResponse(responseCode = "200", description = "Ficha do modelo", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "502", ref = "#/components/responses/BadGateway")
    public ResponseEntity<String> modelCard() {
        return ResponseEntity.ok(accidentService.getModelCard());
    }
}
