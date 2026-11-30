package com.esuena.ingestion.api;

import com.esuena.ingestion.application.IngestionAlreadyRunningException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class IngestionApiExceptionHandler {

    @ExceptionHandler(IngestionAlreadyRunningException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ProblemDetail rejectOverlappingIngestion(IngestionAlreadyRunningException alreadyRunning) {
        ProblemDetail conflict = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, alreadyRunning.getMessage());
        conflict.setTitle("Ingestion in progress");
        return conflict;
    }
}
