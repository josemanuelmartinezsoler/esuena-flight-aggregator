package com.esuena.search.infrastructure.persistence;

record SegmentJsonRow(
        String flightNumber,
        String origin,
        String destination,
        String departureTime,
        String arrivalTime) {
}
