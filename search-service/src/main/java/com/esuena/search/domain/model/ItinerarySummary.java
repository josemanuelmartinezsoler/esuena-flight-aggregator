package com.esuena.search.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record ItinerarySummary(
        long id,
        String provider,
        String carrier,
        List<String> flightNumbers,
        String origin,
        String destination,
        Instant departureTime,
        Instant arrivalTime,
        int stops,
        List<SegmentSummary> segments,
        BigDecimal finalPrice,
        String currency) {

    public ItinerarySummary {
        Objects.requireNonNull(provider, "The provider is required");
        Objects.requireNonNull(carrier, "The airline is required");
        Objects.requireNonNull(origin, "The origin is required");
        Objects.requireNonNull(destination, "The destination is required");
        Objects.requireNonNull(departureTime, "The departure time is required");
        Objects.requireNonNull(arrivalTime, "The arrival time is required");
        Objects.requireNonNull(finalPrice, "The final price is required");
        Objects.requireNonNull(currency, "The currency is required");
        flightNumbers = List.copyOf(flightNumbers);
        segments = List.copyOf(segments);
    }
}
