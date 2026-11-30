package com.esuena.ingestion.domain.port;

import com.esuena.ingestion.domain.model.PricedItinerary;

import java.util.List;

public interface ItineraryRepository {

    int saveKeepingCheapest(List<PricedItinerary> pricedItineraries);
}
