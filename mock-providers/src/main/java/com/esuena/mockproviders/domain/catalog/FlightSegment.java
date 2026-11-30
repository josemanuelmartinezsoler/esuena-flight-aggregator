package com.esuena.mockproviders.domain.catalog;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

public record FlightSegment(
        String carrierCode,
        String flightNumber,
        String originAirport,
        String destinationAirport,
        Instant departureTime,
        Instant arrivalTime) {

    public FlightSegment {
        Objects.requireNonNull(carrierCode, "carrierCode");
        Objects.requireNonNull(flightNumber, "flightNumber");
        Objects.requireNonNull(originAirport, "originAirport");
        Objects.requireNonNull(destinationAirport, "destinationAirport");
        Objects.requireNonNull(departureTime, "departureTime");
        Objects.requireNonNull(arrivalTime, "arrivalTime");
    }

    public Duration flightDuration() {
        return Duration.between(departureTime, arrivalTime);
    }
}
