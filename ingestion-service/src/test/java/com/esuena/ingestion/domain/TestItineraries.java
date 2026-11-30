package com.esuena.ingestion.domain;

import com.esuena.ingestion.domain.model.AirportCode;
import com.esuena.ingestion.domain.model.CarrierCode;
import com.esuena.ingestion.domain.model.FlightSegment;
import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.Money;
import com.esuena.ingestion.domain.model.ProviderName;

import java.time.Instant;
import java.util.List;

public final class TestItineraries {

    public static final Instant MADRID_DEPARTURE = Instant.parse("2026-12-01T08:30:00Z");
    public static final Instant PARIS_ARRIVAL = Instant.parse("2026-12-01T10:35:00Z");
    public static final Instant PARIS_DEPARTURE = Instant.parse("2026-12-01T12:00:00Z");
    public static final Instant AMSTERDAM_ARRIVAL = Instant.parse("2026-12-01T13:20:00Z");

    private TestItineraries() {
    }

    public static FlightSegment segment(String flightNumber, String origin, String destination,
                                        Instant departureTime, Instant arrivalTime) {
        return new FlightSegment(flightNumber, AirportCode.of(origin), AirportCode.of(destination),
                departureTime, arrivalTime);
    }

    public static Itinerary madridToAmsterdamViaParis(ProviderName provider, String price) {
        FlightSegment madridToParis = segment("AF1001", "MAD", "CDG", MADRID_DEPARTURE, PARIS_ARRIVAL);
        FlightSegment parisToAmsterdam = segment("AF1240", "CDG", "AMS", PARIS_DEPARTURE, AMSTERDAM_ARRIVAL);
        return itinerary(provider, "AF", price, List.of(madridToParis, parisToAmsterdam));
    }

    public static Itinerary directMadridToParis(ProviderName provider, String price) {
        FlightSegment madridToParis = segment("AF1001", "MAD", "CDG", MADRID_DEPARTURE, PARIS_ARRIVAL);
        return itinerary(provider, "AF", price, List.of(madridToParis));
    }

    public static Itinerary itinerary(ProviderName provider, String carrier, String price, List<FlightSegment> segments) {
        return new Itinerary(provider, CarrierCode.of(carrier), segments, Money.of(price, "EUR"));
    }
}
