package com.esuena.search.api;

import com.esuena.search.domain.status.ProviderStatus;

public record ProviderStatusResponse(
        String provider,
        String status,
        int itineraryCount,
        long durationMs,
        String failureDetail) {

    static ProviderStatusResponse from(ProviderStatus providerStatus) {
        return new ProviderStatusResponse(
                providerStatus.provider(),
                providerStatus.status().name(),
                providerStatus.itineraryCount(),
                providerStatus.durationMs(),
                providerStatus.failureDetail());
    }
}
