package com.esuena.ingestion.api;

import com.esuena.ingestion.domain.provider.ProviderFetchResult;

public record ProviderFetchResultResponse(
        String provider,
        String status,
        int itineraryCount,
        long durationMs,
        String failureDetail) {

    static ProviderFetchResultResponse from(ProviderFetchResult providerResult) {
        return new ProviderFetchResultResponse(
                providerResult.provider().name(),
                providerResult.status().name(),
                providerResult.itineraryCount(),
                providerResult.duration().toMillis(),
                providerResult.failureDetail());
    }
}
