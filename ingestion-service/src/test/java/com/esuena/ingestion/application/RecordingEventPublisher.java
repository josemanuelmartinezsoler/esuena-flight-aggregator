package com.esuena.ingestion.application;

import com.esuena.ingestion.domain.ingestion.IngestionCompleted;
import com.esuena.ingestion.domain.port.IngestionEventPublisher;

import java.util.ArrayList;
import java.util.List;

public final class RecordingEventPublisher implements IngestionEventPublisher {

    private final List<IngestionCompleted> publishedEvents = new ArrayList<>();

    @Override
    public synchronized void publish(IngestionCompleted ingestionCompleted) {
        publishedEvents.add(ingestionCompleted);
    }

    public synchronized List<IngestionCompleted> publishedEvents() {
        return List.copyOf(publishedEvents);
    }
}
