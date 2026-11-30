package com.esuena.ingestion.domain.port;

import com.esuena.ingestion.domain.ingestion.IngestionCompleted;

public interface IngestionEventPublisher {

    void publish(IngestionCompleted ingestionCompleted);
}
