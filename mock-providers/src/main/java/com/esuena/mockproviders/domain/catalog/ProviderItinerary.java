package com.esuena.mockproviders.domain.catalog;

import com.esuena.mockproviders.domain.ProviderName;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

public record ProviderItinerary(
        String providerItineraryId,
        ProviderName provider,
        String carrierCode,
        BigDecimal totalPrice,
        String currency,
        List<FlightSegment> segments) {

    public ProviderItinerary {
        Objects.requireNonNull(providerItineraryId, "providerItineraryId");
        Objects.requireNonNull(provider, "provider");
        Objects.requireNonNull(carrierCode, "carrierCode");
        Objects.requireNonNull(totalPrice, "totalPrice");
        Objects.requireNonNull(currency, "currency");
        segments = List.copyOf(segments);
    }
}
