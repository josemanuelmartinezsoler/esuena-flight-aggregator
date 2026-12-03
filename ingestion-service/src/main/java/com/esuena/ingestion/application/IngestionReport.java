package com.esuena.ingestion.application;

import com.esuena.ingestion.domain.ingestion.IngestionCompleted;
import com.esuena.ingestion.domain.ingestion.IngestionOutcome;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.domain.provider.ProviderFetchResult;
import com.esuena.ingestion.domain.validation.RejectionReason;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public record IngestionReport(
        String ingestionId,
        IngestionTrigger trigger,
        Instant startedAt,
        Instant finishedAt,
        IngestionOutcome outcome,
        List<ProviderFetchResult> providerResults,
        int itinerariesReceived,
        Map<RejectionReason, Integer> rejectionsByReason,
        int itinerariesRejected,
        int uniqueItineraries,
        int itinerariesStored,
        Map<ProviderName, BigDecimal> markupPercentageByProvider) {

    public IngestionReport {
        providerResults = List.copyOf(providerResults);
        rejectionsByReason = copyInEnumOrder(rejectionsByReason);
        markupPercentageByProvider = copyInProviderOrder(markupPercentageByProvider);
    }

    public Duration duration() {
        return Duration.between(startedAt, finishedAt);
    }

    public IngestionCompleted toCompletedEvent() {
        return new IngestionCompleted(
                ingestionId,
                startedAt,
                finishedAt,
                outcome,
                providerResults,
                itinerariesReceived,
                itinerariesRejected,
                uniqueItineraries,
                itinerariesStored);
    }

    private static Map<RejectionReason, Integer> copyInEnumOrder(Map<RejectionReason, Integer> rejectionsByReason) {
        Map<RejectionReason, Integer> orderedCopy = new EnumMap<>(RejectionReason.class);
        orderedCopy.putAll(rejectionsByReason);
        return Collections.unmodifiableMap(orderedCopy);
    }

    private static Map<ProviderName, BigDecimal> copyInProviderOrder(Map<ProviderName, BigDecimal> markupPercentageByProvider) {
        Map<ProviderName, BigDecimal> orderedCopy = new EnumMap<>(ProviderName.class);
        orderedCopy.putAll(markupPercentageByProvider);
        return Collections.unmodifiableMap(orderedCopy);
    }
}
