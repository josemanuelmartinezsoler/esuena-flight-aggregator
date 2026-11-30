package com.esuena.ingestion.infrastructure.persistence;

import com.esuena.ingestion.domain.model.FlightSegment;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

final class SegmentsJsonWriter {

    private final ObjectMapper objectMapper;

    SegmentsJsonWriter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    String toJson(List<FlightSegment> segments) {
        List<SegmentJsonRow> segmentRows = new ArrayList<>();
        for (FlightSegment segment : segments) {
            segmentRows.add(new SegmentJsonRow(
                    segment.flightNumber(),
                    segment.origin().value(),
                    segment.destination().value(),
                    segment.departureTime().toString(),
                    segment.arrivalTime().toString()));
        }
        try {
            return objectMapper.writeValueAsString(segmentRows);
        } catch (JsonProcessingException impossible) {
            throw new IllegalStateException("Could not convert the legs to JSON", impossible);
        }
    }
}
