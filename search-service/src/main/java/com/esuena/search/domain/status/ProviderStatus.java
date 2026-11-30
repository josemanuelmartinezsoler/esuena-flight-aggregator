package com.esuena.search.domain.status;

import java.util.Objects;

public record ProviderStatus(
        String provider,
        ProviderFetchStatus status,
        int itineraryCount,
        long durationMs,
        String failureDetail) {

    public ProviderStatus {
        Objects.requireNonNull(provider, "The provider name is required");
        Objects.requireNonNull(status, "The provider status is required");
    }

    public boolean isOk() {
        return status == ProviderFetchStatus.OK;
    }
}
