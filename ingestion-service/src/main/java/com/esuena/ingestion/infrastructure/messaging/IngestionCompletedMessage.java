package com.esuena.ingestion.infrastructure.messaging;

import java.util.List;

record IngestionCompletedMessage(
        String eventType,
        String ingestionId,
        String startedAt,
        String finishedAt,
        String outcome,
        int itinerariesReceived,
        int itinerariesRejected,
        int uniqueItineraries,
        int itinerariesStored,
        List<ProviderStatusMessage> providers) {
}
