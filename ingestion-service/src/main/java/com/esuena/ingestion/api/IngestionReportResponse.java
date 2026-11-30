package com.esuena.ingestion.api;

import com.esuena.ingestion.application.IngestionReport;
import com.esuena.ingestion.domain.provider.ProviderFetchResult;
import com.esuena.ingestion.domain.validation.RejectionReason;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record IngestionReportResponse(
        String ingestionId,
        String trigger,
        String startedAt,
        String finishedAt,
        long durationMs,
        String outcome,
        List<ProviderFetchResultResponse> providers,
        int itinerariesReceived,
        int itinerariesRejected,
        Map<String, Integer> rejectionsByReason,
        int uniqueItineraries,
        int itinerariesStored,
        BigDecimal markupPercentage) {

    static IngestionReportResponse from(IngestionReport report) {
        return new IngestionReportResponse(
                report.ingestionId(),
                report.trigger().name(),
                report.startedAt().toString(),
                report.finishedAt().toString(),
                report.duration().toMillis(),
                report.outcome().name(),
                toProviderResponses(report.providerResults()),
                report.itinerariesReceived(),
                report.itinerariesRejected(),
                toReasonNames(report.rejectionsByReason()),
                report.uniqueItineraries(),
                report.itinerariesStored(),
                report.markupPercentage());
    }

    private static List<ProviderFetchResultResponse> toProviderResponses(List<ProviderFetchResult> providerResults) {
        List<ProviderFetchResultResponse> providerResponses = new ArrayList<>();
        for (ProviderFetchResult providerResult : providerResults) {
            providerResponses.add(ProviderFetchResultResponse.from(providerResult));
        }
        return providerResponses;
    }

    private static Map<String, Integer> toReasonNames(Map<RejectionReason, Integer> rejectionsByReason) {
        Map<String, Integer> rejectionsByReasonName = new LinkedHashMap<>();
        for (Map.Entry<RejectionReason, Integer> rejection : rejectionsByReason.entrySet()) {
            rejectionsByReasonName.put(rejection.getKey().name(), rejection.getValue());
        }
        return rejectionsByReasonName;
    }
}
