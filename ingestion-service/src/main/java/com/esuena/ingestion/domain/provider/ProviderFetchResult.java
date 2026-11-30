package com.esuena.ingestion.domain.provider;

import com.esuena.ingestion.domain.model.ProviderName;

import java.time.Duration;
import java.util.Objects;

public record ProviderFetchResult(
        ProviderName provider,
        ProviderFetchStatus status,
        int itineraryCount,
        Duration duration,
        String failureDetail) {

    public ProviderFetchResult {
        Objects.requireNonNull(provider, "The provider is required");
        Objects.requireNonNull(status, "The status is required");
        Objects.requireNonNull(duration, "The duration is required");
        if (itineraryCount < 0) {
            throw new IllegalArgumentException("The number of itineraries cannot be negative");
        }
    }

    public static ProviderFetchResult succeeded(ProviderName provider, int itineraryCount, Duration duration) {
        return new ProviderFetchResult(provider, ProviderFetchStatus.OK, itineraryCount, duration, null);
    }

    public static ProviderFetchResult failed(
            ProviderName provider, ProviderFetchStatus status, Duration duration, String failureDetail) {
        if (status == ProviderFetchStatus.OK) {
            throw new IllegalArgumentException("A failure cannot have the OK status");
        }
        return new ProviderFetchResult(provider, status, 0, duration, failureDetail);
    }

    public boolean isOk() {
        return status == ProviderFetchStatus.OK;
    }
}
