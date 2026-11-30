package com.esuena.ingestion.domain.ingestion;

import com.esuena.ingestion.domain.provider.ProviderFetchResult;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record IngestionCompleted(
        String ingestionId,
        Instant startedAt,
        Instant finishedAt,
        IngestionOutcome outcome,
        List<ProviderFetchResult> providerResults,
        int itinerariesReceived,
        int itinerariesRejected,
        int uniqueItineraries,
        int itinerariesStored) {

    public IngestionCompleted {
        Objects.requireNonNull(ingestionId, "The ingestion id is required");
        Objects.requireNonNull(startedAt, "The start time is required");
        Objects.requireNonNull(finishedAt, "The end time is required");
        Objects.requireNonNull(outcome, "The outcome is required");
        providerResults = List.copyOf(providerResults);
    }
}
