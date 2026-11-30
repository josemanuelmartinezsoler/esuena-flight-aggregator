package com.esuena.mockproviders.infrastructure.format;

import com.esuena.mockproviders.domain.ProviderName;
import com.esuena.mockproviders.domain.catalog.FlightSegment;
import com.esuena.mockproviders.domain.catalog.ProviderItinerary;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

final class SampleItineraries {

    private SampleItineraries() {
    }

    static ProviderItinerary madridToAmsterdamViaParis(ProviderName provider) {
        FlightSegment madridToParis = new FlightSegment("AF", "AF1001", "MAD", "CDG",
                Instant.parse("2026-12-01T08:30:00Z"), Instant.parse("2026-12-01T10:35:00Z"));
        FlightSegment parisToAmsterdam = new FlightSegment("AF", "AF1240", "CDG", "AMS",
                Instant.parse("2026-12-01T12:00:00Z"), Instant.parse("2026-12-01T13:20:00Z"));
        return new ProviderItinerary(provider.itineraryIdPrefix() + "-000001", provider, "AF",
                new BigDecimal("123.45"), "EUR", List.of(madridToParis, parisToAmsterdam));
    }
}
