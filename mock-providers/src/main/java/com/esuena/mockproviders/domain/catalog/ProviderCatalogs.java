package com.esuena.mockproviders.domain.catalog;

import com.esuena.mockproviders.domain.ProviderName;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class ProviderCatalogs {

    private final Map<ProviderName, List<ProviderItinerary>> itinerariesByProvider;

    public ProviderCatalogs(Map<ProviderName, List<ProviderItinerary>> itinerariesByProvider) {
        this.itinerariesByProvider = new EnumMap<>(ProviderName.class);
        for (ProviderName provider : ProviderName.values()) {
            List<ProviderItinerary> itineraries = itinerariesByProvider.get(provider);
            if (itineraries == null) {
                throw new IllegalArgumentException("Missing catalog for provider " + provider);
            }
            this.itinerariesByProvider.put(provider, List.copyOf(itineraries));
        }
    }

    public List<ProviderItinerary> catalogOf(ProviderName provider) {
        return itinerariesByProvider.get(provider);
    }

    public int totalItineraryCount() {
        int total = 0;
        for (List<ProviderItinerary> itineraries : itinerariesByProvider.values()) {
            total = total + itineraries.size();
        }
        return total;
    }
}
