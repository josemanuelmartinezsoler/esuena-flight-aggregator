package com.esuena.ingestion.domain.model;

import java.time.Instant;
import java.util.Objects;

public record FlightSegment(
        String flightNumber,
        AirportCode origin,
        AirportCode destination,
        Instant departureTime,
        Instant arrivalTime) {

    public FlightSegment {
        Objects.requireNonNull(flightNumber, "The flight number is required");
        Objects.requireNonNull(origin, "The origin airport is required");
        Objects.requireNonNull(destination, "The destination airport is required");
        Objects.requireNonNull(departureTime, "The departure time is required");
        Objects.requireNonNull(arrivalTime, "The arrival time is required");
        flightNumber = flightNumber.trim().toUpperCase();
        if (flightNumber.isEmpty()) {
            throw new IllegalArgumentException("The flight number cannot be empty");
        }
        if (!arrivalTime.isAfter(departureTime)) {
            throw new IllegalArgumentException("Flight " + flightNumber + " lands before it takes off");
        }
    }
}
