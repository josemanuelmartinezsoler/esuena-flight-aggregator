package com.esuena.ingestion.infrastructure.provider.alpha;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
record AlphaSegmentJson(
        String carrier,
        String flightNumber,
        String origin,
        String destination,
        String departureTime,
        String arrivalTime) {
}
