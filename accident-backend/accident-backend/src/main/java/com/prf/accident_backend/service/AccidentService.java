package com.prf.accident_backend.service;

import java.util.Map;
import java.util.function.Supplier;

import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

import com.prf.accident_backend.client.AccidentClient;
import com.prf.accident_backend.dto.AccidentRequest;
import com.prf.accident_backend.dto.AccidentResponse;
import com.prf.accident_backend.exception.PythonApiException;

@Service
public class AccidentService {

    private final AccidentClient accidentClient;

    public AccidentService(AccidentClient accidentClient) {
        this.accidentClient = accidentClient;
    }

    public AccidentResponse predict(AccidentRequest request) {
        return execute(() -> accidentClient.predict(request));
    }

    public Map<String, Object> health() {
        return execute(accidentClient::health);
    }

    public Map<String, Object> getModel() {
        return execute(accidentClient::getModel);
    }

    public String getModelCard() {
        return execute(accidentClient::getModelCard);
    }

    private <T> T execute(Supplier<T> action) {
        try {
            return action.get();
        } catch (RestClientException e) {
            throw new PythonApiException(
                    "Erro na comunicação com a API Python.", e
            );
        }
    }
}