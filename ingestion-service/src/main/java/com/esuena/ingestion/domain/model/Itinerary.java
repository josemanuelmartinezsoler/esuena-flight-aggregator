package com.esuena.ingestion.domain.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public record Itinerary(
        ProviderName provider,
        CarrierCode carrier,
        List<FlightSegment> segments,
        Money basePrice) {

    public Itinerary {
        Objects.requireNonNull(provider, "The provider is required");
        Objects.requireNonNull(carrier, "The airline is required");
        Objects.requireNonNull(segments, "The list of legs is required (it may be empty)");
        Objects.requireNonNull(basePrice, "The base price is required");
        segments = List.copyOf(segments);
    }

    public boolean hasNoSegments() {
        return segments.isEmpty();
    }

    public AirportCode origin() {
        return firstSegment().origin();
    }

    public AirportCode destination() {
        return lastSegment().destination();
    }

    public Instant departureTime() {
        return firstSegment().departureTime();
    }

    public Instant arrivalTime() {
        return lastSegment().arrivalTime();
    }

    public int stopCount() {
        requireSegments();
        return segments.size() - 1;
    }

    public List<String> flightNumbers() {
        List<String> flightNumbers = new ArrayList<>();
        for (FlightSegment segment : segments) {
            flightNumbers.add(segment.flightNumber());
        }
        return flightNumbers;
    }

    public List<AirportCode> routeAirports() {
        List<AirportCode> routeAirports = new ArrayList<>();
        if (segments.isEmpty()) {
            return routeAirports;
        }
        routeAirports.add(firstSegment().origin());
        for (FlightSegment segment : segments) {
            routeAirports.add(segment.destination());
        }
        return routeAirports;
    }

    public List<Instant> departureTimes() {
        List<Instant> departureTimes = new ArrayList<>();
        for (FlightSegment segment : segments) {
            departureTimes.add(segment.departureTime());
        }
        return departureTimes;
    }

    public List<Connection> connections() {
        List<Connection> connections = new ArrayList<>();
        for (int index = 0; index + 1 < segments.size(); index++) {
            connections.add(new Connection(segments.get(index), segments.get(index + 1)));
        }
        return connections;
    }

    public DedupKey dedupKey() {
        return DedupKey.of(this);
    }

    public boolean isCheaperThan(Itinerary other) {
        return basePrice.isCheaperThan(other.basePrice);
    }

    private FlightSegment firstSegment() {
        requireSegments();
        return segments.get(0);
    }

    private FlightSegment lastSegment() {
        requireSegments();
        return segments.get(segments.size() - 1);
    }

    private void requireSegments() {
        if (segments.isEmpty()) {
            throw new IllegalStateException("This itinerary has no legs: the validator should have dropped it");
        }
    }
}
