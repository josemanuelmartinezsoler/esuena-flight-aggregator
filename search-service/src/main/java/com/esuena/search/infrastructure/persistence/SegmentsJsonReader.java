package com.esuena.search.infrastructure.persistence;

import com.esuena.search.domain.model.SegmentSummary;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

final class SegmentsJsonReader {

    private final ObjectReader segmentArrayReader;

    SegmentsJsonReader(ObjectMapper objectMapper) {
        this.segmentArrayReader = objectMapper
                .readerFor(SegmentJsonRow[].class)
                .without(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    }

    List<SegmentSummary> fromJson(String segmentsJson) {
        SegmentJsonRow[] segmentRows = readRows(segmentsJson);
        List<SegmentSummary> segments = new ArrayList<>();
        for (SegmentJsonRow segmentRow : segmentRows) {
            segments.add(new SegmentSummary(
                    segmentRow.flightNumber(),
                    segmentRow.origin(),
                    segmentRow.destination(),
                    Instant.parse(segmentRow.departureTime()),
                    Instant.parse(segmentRow.arrivalTime())));
        }
        return segments;
    }

    private SegmentJsonRow[] readRows(String segmentsJson) {
        try {
            return segmentArrayReader.readValue(segmentsJson);
        } catch (JsonProcessingException unreadableJson) {
            throw new IllegalStateException("The segments column does not contain valid legs JSON", unreadableJson);
        }
    }
}
