package com.esuena.ingestion.infrastructure.persistence;

import com.esuena.ingestion.domain.model.PricedItinerary;

import java.util.Comparator;

final class PricedItineraryByDedupKeyOrder implements Comparator<PricedItinerary> {

    @Override
    public int compare(PricedItinerary first, PricedItinerary second) {
        return first.dedupKey().compareTo(second.dedupKey());
    }
}
