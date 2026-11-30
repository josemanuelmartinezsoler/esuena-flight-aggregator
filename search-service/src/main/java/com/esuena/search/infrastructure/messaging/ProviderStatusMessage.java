package com.esuena.search.infrastructure.messaging;

record ProviderStatusMessage(
        String provider,
        String status,
        int itineraryCount,
        long durationMs,
        String failureDetail) {
}
