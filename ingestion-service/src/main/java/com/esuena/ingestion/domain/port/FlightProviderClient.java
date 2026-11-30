package com.esuena.ingestion.domain.port;

import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.domain.provider.ProviderFetchException;

import java.util.List;

public interface FlightProviderClient {

    ProviderName providerName();

    List<Itinerary> fetchItineraries();
}
