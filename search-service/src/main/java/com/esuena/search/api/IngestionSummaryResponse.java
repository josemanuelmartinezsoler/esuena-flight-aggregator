package com.esuena.search.api;

import com.esuena.search.domain.status.ProviderStatus;
import com.esuena.search.domain.status.ProviderStatusSnapshot;

import java.util.ArrayList;
import java.util.List;

public record IngestionSummaryResponse(
        String ingestionId,
        String startedAt,
        String finishedAt,
        String outcome,
        int itinerariesReceived,
        int itinerariesRejected,
        int uniqueItineraries,
        int itinerariesStored,
        List<ProviderStatusResponse> providers) {

    static IngestionSummaryResponse from(ProviderStatusSnapshot snapshot) {
        List<ProviderStatusResponse> providerResponses = new ArrayList<>();
        for (ProviderStatus providerStatus : snapshot.providers()) {
            providerResponses.add(ProviderStatusResponse.from(providerStatus));
        }
        return new IngestionSummaryResponse(
                snapshot.ingestionId(),
                snapshot.startedAt().toString(),
                snapshot.finishedAt().toString(),
                snapshot.outcome().name(),
                snapshot.itinerariesReceived(),
                snapshot.itinerariesRejected(),
                snapshot.uniqueItineraries(),
                snapshot.itinerariesStored(),
                providerResponses);
    }
}
