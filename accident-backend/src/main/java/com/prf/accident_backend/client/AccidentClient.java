package com.prf.accident_backend.client;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.prf.accident_backend.dto.AccidentRequest;
import com.prf.accident_backend.dto.AccidentResponse;

@Component
public class AccidentClient {

    private final RestClient restClient;

    public AccidentClient(
            @Value("${python.api.url:http://localhost:8000}") String url) {

        SimpleClientHttpRequestFactory factory =
                new SimpleClientHttpRequestFactory();

        factory.setConnectTimeout(5000);
        factory.setReadTimeout(120000);

        this.restClient = RestClient.builder()
                .baseUrl(url)
                .requestFactory(factory)
                .build();
    }

    public AccidentResponse predict(AccidentRequest request) {

        return restClient.post()
                .uri("/predict")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(AccidentResponse.class);
    }

    public Map<String, Object> health() {

        return restClient.get()
                .uri("/health")
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }

    public Map<String, Object> getModel() {

        return restClient.get()
                .uri("/model")
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }

    public String getModelCard() {

        return restClient.get()
                .uri("/model-card")
                .retrieve()
                .body(String.class);
    }
}