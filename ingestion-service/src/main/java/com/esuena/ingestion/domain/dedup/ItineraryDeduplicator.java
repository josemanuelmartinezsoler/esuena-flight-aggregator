package com.esuena.ingestion.domain.dedup;

import com.esuena.ingestion.domain.model.DedupKey;
import com.esuena.ingestion.domain.model.PricedItinerary;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ItineraryDeduplicator {

    // Compares final prices (after markup): that is what the customer pays, and each provider has its own markup.
    public List<PricedItinerary> keepCheapestPerDedupKey(List<PricedItinerary> pricedItineraries) {
        Map<DedupKey, PricedItinerary> cheapestItineraryByDedupKey = new LinkedHashMap<>();

        for (PricedItinerary candidate : pricedItineraries) {
            DedupKey dedupKey = candidate.dedupKey();
            PricedItinerary cheapestSoFar = cheapestItineraryByDedupKey.get(dedupKey);
            if (cheapestSoFar == null || candidate.isCheaperThan(cheapestSoFar)) {
                cheapestItineraryByDedupKey.put(dedupKey, candidate);
            }
        }
        return new ArrayList<>(cheapestItineraryByDedupKey.values());
    }
}
