package com.esuena.search.infrastructure.cache;

import java.math.BigDecimal;
import java.util.List;

record CachedItinerary(
        long id,
        String provider,
        String carrier,
        List<String> flightNumbers,
        String origin,
        String destination,
        String departureTime,
        String arrivalTime,
        int stops,
        List<CachedSegment> segments,
        BigDecimal finalPrice,
        String currency) {
}
