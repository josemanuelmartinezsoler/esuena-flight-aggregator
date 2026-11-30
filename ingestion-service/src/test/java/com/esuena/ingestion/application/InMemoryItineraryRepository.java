package com.esuena.ingestion.application;

import com.esuena.ingestion.domain.model.PricedItinerary;
import com.esuena.ingestion.domain.port.ItineraryRepository;

import java.util.ArrayList;
import java.util.List;

public final class InMemoryItineraryRepository implements ItineraryRepository {

    private final List<PricedItinerary> savedItineraries = new ArrayList<>();

    @Override
    public synchronized int saveKeepingCheapest(List<PricedItinerary> pricedItineraries) {
        savedItineraries.addAll(pricedItineraries);
        return pricedItineraries.size();
    }

    public synchronized List<PricedItinerary> savedItineraries() {
        return List.copyOf(savedItineraries);
    }
}
