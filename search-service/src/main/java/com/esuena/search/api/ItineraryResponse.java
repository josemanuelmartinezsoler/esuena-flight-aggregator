package com.esuena.search.api;

import com.esuena.search.domain.model.ItinerarySummary;
import com.esuena.search.domain.model.SegmentSummary;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public record ItineraryResponse(
        long id,
        String provider,
        String carrier,
        List<String> flightNumbers,
        String origin,
        String destination,
        String departureTime,
        String arrivalTime,
        int stops,
        List<SegmentResponse> segments,
        BigDecimal finalPrice,
        String currency) {

    static ItineraryResponse from(ItinerarySummary itinerary) {
        return new ItineraryResponse(
                itinerary.id(),
                itinerary.provider(),
                itinerary.carrier(),
                itinerary.flightNumbers(),
                itinerary.origin(),
                itinerary.destination(),
                itinerary.departureTime().toString(),
                itinerary.arrivalTime().toString(),
                itinerary.stops(),
                toSegmentResponses(itinerary.segments()),
                itinerary.finalPrice(),
                itinerary.currency());
    }

    private static List<SegmentResponse> toSegmentResponses(List<SegmentSummary> segments) {
        List<SegmentResponse> segmentResponses = new ArrayList<>();
        for (SegmentSummary segment : segments) {
            segmentResponses.add(SegmentResponse.from(segment));
        }
        return segmentResponses;
    }
}
