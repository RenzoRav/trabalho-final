package com.prf.accident_backend.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.BAD_GATEWAY)
public class PythonApiException extends RuntimeException {

    public PythonApiException(String message) {
        super(message);
    }

    public PythonApiException(String message, Throwable cause) {
        super(message, cause);
    }
}