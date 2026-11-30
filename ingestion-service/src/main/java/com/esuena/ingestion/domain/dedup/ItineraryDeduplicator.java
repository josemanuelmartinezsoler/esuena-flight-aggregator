package com.esuena.ingestion.domain.dedup;

import com.esuena.ingestion.domain.model.DedupKey;
import com.esuena.ingestion.domain.model.Itinerary;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ItineraryDeduplicator {

    public List<Itinerary> keepCheapestPerDedupKey(List<Itinerary> itineraries) {
        Map<DedupKey, Itinerary> cheapestItineraryByDedupKey = new LinkedHashMap<>();

        for (Itinerary candidate : itineraries) {
            DedupKey dedupKey = candidate.dedupKey();
            Itinerary cheapestSoFar = cheapestItineraryByDedupKey.get(dedupKey);
            if (cheapestSoFar == null || candidate.isCheaperThan(cheapestSoFar)) {
                cheapestItineraryByDedupKey.put(dedupKey, candidate);
            }
        }
        return new ArrayList<>(cheapestItineraryByDedupKey.values());
    }
}
