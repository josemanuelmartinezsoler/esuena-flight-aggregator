package com.esuena.ingestion.domain.model;

import java.time.Duration;

public record Connection(FlightSegment arrivingFlight, FlightSegment departingFlight) {

    public Duration layover() {
        return Duration.between(arrivingFlight.arrivalTime(), departingFlight.departureTime());
    }

    public boolean changesAirport() {
        return !arrivingFlight.destination().equals(departingFlight.origin());
    }
}
