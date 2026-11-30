package com.prf.accident_backend.client;

import java.util.Map;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import com.prf.accident_backend.dto.AccidentRequest;
import com.prf.accident_backend.dto.AccidentResponse;

@FeignClient(name = "accident-python", url = "${python.api.url}")
public interface AccidentClient {
    @PostMapping(value = "/predict", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    AccidentResponse predict(@RequestBody AccidentRequest request);

    @GetMapping(value = "/health", produces = MediaType.APPLICATION_JSON_VALUE)
    Map<String, Object> health();

    @GetMapping(value = "/model", produces = MediaType.APPLICATION_JSON_VALUE)
    Map<String, Object> getModel();

    @GetMapping(value = "/model-card", produces = MediaType.TEXT_PLAIN_VALUE)
    String getModelCard();
}
