package com.esuena.search.api;

import com.esuena.search.domain.model.SegmentSummary;

public record SegmentResponse(
        String flightNumber,
        String origin,
        String destination,
        String departureTime,
        String arrivalTime) {

    static SegmentResponse from(SegmentSummary segment) {
        return new SegmentResponse(
                segment.flightNumber(),
                segment.origin(),
                segment.destination(),
                segment.departureTime().toString(),
                segment.arrivalTime().toString());
    }
}
