package com.esuena.ingestion.infrastructure.provider;

public class MalformedProviderResponseException extends RuntimeException {

    public MalformedProviderResponseException(String message) {
        super(message);
    }

    public MalformedProviderResponseException(String message, Throwable cause) {
        super(message, cause);
    }
}
