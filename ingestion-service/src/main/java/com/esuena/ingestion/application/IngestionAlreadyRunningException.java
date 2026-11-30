package com.esuena.ingestion.application;

public class IngestionAlreadyRunningException extends RuntimeException {

    public IngestionAlreadyRunningException() {
        super("An ingestion is already running; wait for it to finish before launching another");
    }
}
