package com.esuena.ingestion.domain.validation;

import com.esuena.ingestion.domain.model.Itinerary;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public record ValidationOutcome(List<Itinerary> validItineraries, Map<RejectionReason, Integer> rejectionsByReason) {

    public ValidationOutcome {
        validItineraries = List.copyOf(validItineraries);
        rejectionsByReason = copyInEnumOrder(rejectionsByReason);
    }

    private static Map<RejectionReason, Integer> copyInEnumOrder(Map<RejectionReason, Integer> rejectionsByReason) {
        Map<RejectionReason, Integer> orderedCopy = new EnumMap<>(RejectionReason.class);
        orderedCopy.putAll(rejectionsByReason);
        return Collections.unmodifiableMap(orderedCopy);
    }

    public int rejectedCount() {
        int rejectedCount = 0;
        for (Integer rejectionsForOneReason : rejectionsByReason.values()) {
            rejectedCount = rejectedCount + rejectionsForOneReason;
        }
        return rejectedCount;
    }

    public int rejectionsFor(RejectionReason reason) {
        Integer rejections = rejectionsByReason.get(reason);
        if (rejections == null) {
            return 0;
        }
        return rejections;
    }
}
