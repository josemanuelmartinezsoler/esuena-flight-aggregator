package com.esuena.ingestion.infrastructure.persistence;

record SegmentJsonRow(
        String flightNumber,
        String origin,
        String destination,
        String departureTime,
        String arrivalTime) {
}
