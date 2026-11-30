package com.esuena.ingestion.infrastructure.messaging;

record ProviderStatusMessage(
        String provider,
        String status,
        int itineraryCount,
        long durationMs,
        String failureDetail) {
}
