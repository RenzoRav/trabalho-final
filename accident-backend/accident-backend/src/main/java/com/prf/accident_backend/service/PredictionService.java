package com.prf.accident_backend.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.prf.accident_backend.dto.AccidentRequest;
import com.prf.accident_backend.dto.AccidentResponse;
import com.prf.accident_backend.dto.PredictionResponse;
import com.prf.accident_backend.entity.Prediction;
import com.prf.accident_backend.entity.Role;
import com.prf.accident_backend.entity.User;
import com.prf.accident_backend.exception.PythonApiException;
import com.prf.accident_backend.repository.PredictionRepository;
import com.prf.accident_backend.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

@Service
@RequiredArgsConstructor
public class PredictionService {

    private final PredictionRepository predictionRepository;
    private final UserRepository userRepository;
    private final JsonMapper objectMapper;

    public AccidentResponse predict(
            String email,
            AccidentRequest request,
            AccidentResponse response) {

        User user = findUser(email);

        if (response == null
                || response.probability() == null
                || response.risk() == null
                || response.model_version() == null) {

            throw new PythonApiException(
                    "Resposta inválida da API Python."
            );
        }

        Prediction prediction = new Prediction();

        prediction.setUser(user);

        prediction.setRequestData(
                objectMapper.writeValueAsString(request)
        );

        prediction.setResponseData(
                objectMapper.writeValueAsString(response)
        );

        prediction.setProbability(response.probability());
        prediction.setRisk(response.risk());
        prediction.setModelVersion(response.model_version());

        predictionRepository.save(prediction);

        return response;
    }

    @Transactional(readOnly = true)
    public List<PredictionResponse> findAll(String email) {

        User user = findUser(email);

        List<Prediction> predictions = user.getRole() == Role.ADMIN
                ? predictionRepository.findAllByOrderByCreatedAtDesc()
                : predictionRepository.findByUser_IdOrderByCreatedAtDesc(user.getId());

        return predictions.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public PredictionResponse findById(
            Long id,
            String email) {

        User user = findUser(email);

        Prediction prediction = predictionRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Predição não encontrada."));

        if (user.getRole() != Role.ADMIN
                && !prediction.getUser().getId().equals(user.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Predição não encontrada.");
        }

        return toResponse(prediction);
    }

    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Usuário não encontrado."));
    }

    private PredictionResponse toResponse(Prediction prediction) {
        AccidentRequest request = objectMapper.readValue(
                prediction.getRequestData(), AccidentRequest.class);
        AccidentResponse result = objectMapper.readValue(
                prediction.getResponseData(), AccidentResponse.class);

        return new PredictionResponse(
                prediction.getId(),
                prediction.getUser().getId(),
                request,
                result,
                prediction.getCreatedAt());
    }
}