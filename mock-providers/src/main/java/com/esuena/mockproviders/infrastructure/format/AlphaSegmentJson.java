package com.esuena.mockproviders.infrastructure.format;

public record AlphaSegmentJson(
        String carrier,
        String flightNumber,
        String origin,
        String destination,
        String departureTime,
        String arrivalTime) {
}
