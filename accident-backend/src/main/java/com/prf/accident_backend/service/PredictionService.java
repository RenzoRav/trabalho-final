package com.prf.accident_backend.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.prf.accident_backend.dto.AccidentRequest;
import com.prf.accident_backend.dto.AccidentResponse;
import com.prf.accident_backend.dto.CreatedPredictionResponse;
import com.prf.accident_backend.dto.PredictionResponse;
import com.prf.accident_backend.entity.Analysis;
import com.prf.accident_backend.entity.Prediction;
import com.prf.accident_backend.entity.Role;
import com.prf.accident_backend.entity.User;
import com.prf.accident_backend.exception.PythonApiException;
import com.prf.accident_backend.repository.PredictionRepository;

import jakarta.persistence.criteria.Predicate;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

@Service
@RequiredArgsConstructor
public class PredictionService {
    private static final Set<String> RISK_BANDS = Set.of("baixo", "medio", "alto");

    private final PredictionRepository predictionRepository;
    private final AnalysisService analyses;
    private final AccidentService accidentService;
    private final JsonMapper objectMapper;
    private final Validator validator;

    @Transactional
    public CreatedPredictionResponse predict(String email, AccidentRequest request, AccidentResponse response) {
        User user = analyses.findUser(email);
        Analysis analysis = analyses.create(user, request);
        Prediction prediction = save(analysis, user, request, response);
        return new CreatedPredictionResponse(prediction.getId(), response);
    }

    @Transactional
    public PredictionResponse predictForAnalysis(Long id, String email) {
        User user = analyses.findUser(email);
        Analysis analysis = analyses.findOwnedForUpdate(id, user);
        AccidentRequest request = analyses.readRequest(analysis);
        var violations = validator.validate(request);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
        }
        AccidentResponse result = accidentService.predict(request);
        return toResponse(save(analysis, user, request, result));
    }

    private Prediction save(Analysis analysis, User user, AccidentRequest request, AccidentResponse response) {
        if (response == null
                || response.probability() == null
                || !Double.isFinite(response.probability())
                || response.probability() < 0.0 || response.probability() > 1.0
                || response.risk() == null || !RISK_BANDS.contains(response.risk())
                || response.model_version() == null || response.model_version().isBlank()
                || response.explanation() == null || response.explanation().top_factors() == null) {
            throw new PythonApiException("Resposta inválida da API Python.");
        }

        Prediction prediction = new Prediction();
        prediction.setUser(user);
        prediction.setAnalysis(analysis);
        prediction.setRequestData(objectMapper.writeValueAsString(request));
        prediction.setResponseData(objectMapper.writeValueAsString(response));
        prediction.setProbability(response.probability());
        prediction.setRisk(response.risk());
        prediction.setModelVersion(response.model_version());
        return predictionRepository.save(prediction);
    }

    @Transactional(readOnly = true)
    public List<PredictionResponse> findAll(String email, Long userId, String risk, Instant from, Instant to) {
        if (risk != null && !RISK_BANDS.contains(risk)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Faixa de risco inválida.");
        }
        if (from != null && to != null && !from.isBefore(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O início do período deve ser anterior ao fim.");
        }

        User user = analyses.findUser(email);
        if (user.getRole() != Role.ADMIN && userId != null && !user.getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado.");
        }
        Long visibleUserId = user.getRole() == Role.ADMIN ? userId : user.getId();

        return predictionRepository.findAll((root, query, builder) -> {
            List<Predicate> filters = new ArrayList<>();
            if (visibleUserId != null) {
                filters.add(builder.equal(root.get("user").get("id"), visibleUserId));
            }
            if (risk != null) {
                filters.add(builder.equal(root.get("risk"), risk));
            }
            if (from != null) {
                filters.add(builder.greaterThanOrEqualTo(root.<Instant>get("createdAt"), from));
            }
            if (to != null) {
                filters.add(builder.lessThan(root.<Instant>get("createdAt"), to));
            }
            return builder.and(filters.toArray(Predicate[]::new));
        }, Sort.by(Sort.Direction.DESC, "createdAt", "id")).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<PredictionResponse> findByAnalysis(Long id, String email) {
        analyses.findReadable(id, analyses.findUser(email));
        return predictionRepository.findByAnalysis_IdOrderByCreatedAtDescIdDesc(id)
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public PredictionResponse findById(Long id, String email) {
        User user = analyses.findUser(email);
        Prediction prediction = predictionRepository.findById(id).orElseThrow(this::notFound);
        if (user.getRole() != Role.ADMIN && !prediction.getUser().getId().equals(user.getId())) {
            throw notFound();
        }
        return toResponse(prediction);
    }

    @Transactional
    public PredictionResponse requestReview(Long id, String email) {
        User user = analyses.findUser(email);
        Prediction prediction = predictionRepository.findForUpdate(id).orElseThrow(this::notFound);
        if (!prediction.getUser().getId().equals(user.getId())) {
            throw notFound();
        }
        if (prediction.getReviewRequestedAt() == null) {
            prediction.setReviewRequestedAt(Instant.now().truncatedTo(ChronoUnit.MICROS));
        }
        return toResponse(prediction);
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Predição não encontrada.");
    }

    private PredictionResponse toResponse(Prediction prediction) {
        AccidentRequest request = objectMapper.readValue(prediction.getRequestData(), AccidentRequest.class);
        AccidentResponse result = objectMapper.readValue(prediction.getResponseData(), AccidentResponse.class);
        Analysis analysis = prediction.getAnalysis();
        return new PredictionResponse(prediction.getId(), prediction.getUser().getId(), request, result,
                prediction.getCreatedAt(), analysis == null ? null : analysis.getId(),
                prediction.getReviewRequestedAt());
    }
}
