package com.esuena.ingestion.application;

import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.domain.provider.ProviderFetchResult;
import com.esuena.ingestion.domain.provider.ProviderFetchStatus;

import java.time.Duration;
import java.util.List;

public record ProviderFetchOutcome(ProviderFetchResult result, List<Itinerary> itineraries) {

    public ProviderFetchOutcome {
        itineraries = List.copyOf(itineraries);
    }

    public static ProviderFetchOutcome succeeded(ProviderName provider, List<Itinerary> itineraries, Duration duration) {
        ProviderFetchResult result = ProviderFetchResult.succeeded(provider, itineraries.size(), duration);
        return new ProviderFetchOutcome(result, itineraries);
    }

    public static ProviderFetchOutcome failed(
            ProviderName provider, ProviderFetchStatus status, Duration duration, String failureDetail) {
        ProviderFetchResult result = ProviderFetchResult.failed(provider, status, duration, failureDetail);
        return new ProviderFetchOutcome(result, List.of());
    }
}
