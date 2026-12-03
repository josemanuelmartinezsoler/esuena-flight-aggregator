package com.esuena.ingestion.application;

import com.esuena.ingestion.domain.model.PricedItinerary;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.domain.port.ItineraryRepository;
import com.esuena.ingestion.domain.pricing.MarkupPolicy;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryItineraryRepository implements ItineraryRepository {

    private final List<PricedItinerary> savedItineraries = new ArrayList<>();
    private final Map<ProviderName, BigDecimal> appliedMarkupByProvider = new EnumMap<>(ProviderName.class);
    private final List<ProviderName> repricedProviders = new ArrayList<>();

    @Override
    public synchronized int saveKeepingCheapest(List<PricedItinerary> pricedItineraries) {
        savedItineraries.addAll(pricedItineraries);
        return pricedItineraries.size();
    }

    @Override
    public synchronized Optional<BigDecimal> appliedMarkupPercentage(ProviderName provider) {
        return Optional.ofNullable(appliedMarkupByProvider.get(provider));
    }

    @Override
    public synchronized int repriceFinalPrices(ProviderName provider, MarkupPolicy markupPolicy) {
        repricedProviders.add(provider);
        int repricedRows = 0;
        for (int index = 0; index < savedItineraries.size(); index++) {
            PricedItinerary stored = savedItineraries.get(index);
            if (stored.itinerary().provider() == provider) {
                savedItineraries.set(index, markupPolicy.price(stored.itinerary()));
                repricedRows++;
            }
        }
        return repricedRows;
    }

    @Override
    public synchronized void rememberAppliedMarkup(ProviderName provider, BigDecimal markupPercentage) {
        appliedMarkupByProvider.put(provider, markupPercentage);
    }

    public synchronized List<PricedItinerary> savedItineraries() {
        return List.copyOf(savedItineraries);
    }

    public synchronized List<ProviderName> repricedProviders() {
        return List.copyOf(repricedProviders);
    }
}
