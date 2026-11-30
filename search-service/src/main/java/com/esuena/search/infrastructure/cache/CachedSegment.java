package com.esuena.search.infrastructure.cache;

record CachedSegment(
        String flightNumber,
        String origin,
        String destination,
        String departureTime,
        String arrivalTime) {
}
