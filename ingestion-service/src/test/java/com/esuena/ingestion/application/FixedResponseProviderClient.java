package com.esuena.ingestion.application;

import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.domain.port.FlightProviderClient;
import com.esuena.ingestion.domain.provider.ProviderFetchException;

import java.util.List;

public final class FixedResponseProviderClient implements FlightProviderClient {

    private final ProviderName provider;
    private final List<Itinerary> itineraries;
    private final ProviderFetchException failure;

    private FixedResponseProviderClient(ProviderName provider, List<Itinerary> itineraries, ProviderFetchException failure) {
        this.provider = provider;
        this.itineraries = itineraries;
        this.failure = failure;
    }

    public static FixedResponseProviderClient returning(ProviderName provider, List<Itinerary> itineraries) {
        return new FixedResponseProviderClient(provider, itineraries, null);
    }

    public static FixedResponseProviderClient failingWith(ProviderFetchException failure) {
        return new FixedResponseProviderClient(failure.provider(), List.of(), failure);
    }

    @Override
    public ProviderName providerName() {
        return provider;
    }

    @Override
    public List<Itinerary> fetchItineraries() {
        if (failure != null) {
            throw failure;
        }
        return itineraries;
    }
}
