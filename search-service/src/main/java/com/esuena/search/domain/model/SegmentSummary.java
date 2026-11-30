package com.esuena.search.domain.model;

import java.time.Instant;
import java.util.Objects;

public record SegmentSummary(
        String flightNumber,
        String origin,
        String destination,
        Instant departureTime,
        Instant arrivalTime) {

    public SegmentSummary {
        Objects.requireNonNull(flightNumber, "The flight number is required");
        Objects.requireNonNull(origin, "The leg origin is required");
        Objects.requireNonNull(destination, "The leg destination is required");
        Objects.requireNonNull(departureTime, "The leg departure time is required");
        Objects.requireNonNull(arrivalTime, "The leg arrival time is required");
    }
}
