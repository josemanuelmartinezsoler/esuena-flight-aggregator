package com.esuena.mockproviders.api;

import com.esuena.mockproviders.application.SimulatedProviderFailureException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class SimulatedProviderFailureHandler {

    private static final Logger log = LoggerFactory.getLogger(SimulatedProviderFailureHandler.class);

    @ExceptionHandler(SimulatedProviderFailureException.class)
    public ResponseEntity<String> respondWithInternalServerError(SimulatedProviderFailureException failure) {
        log.info("Answering 500 on purpose: {}", failure.getMessage());
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .contentType(MediaType.TEXT_PLAIN)
                .body("Simulated " + failure.provider() + " outage, please retry later");
    }
}
