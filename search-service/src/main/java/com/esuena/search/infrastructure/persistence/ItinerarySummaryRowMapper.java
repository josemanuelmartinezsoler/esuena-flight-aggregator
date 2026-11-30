package com.esuena.search.infrastructure.persistence;

import com.esuena.search.domain.model.ItinerarySummary;
import com.esuena.search.domain.model.SegmentSummary;
import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

final class ItinerarySummaryRowMapper implements RowMapper<ItinerarySummary> {

    private static final String FLIGHT_NUMBER_SEPARATOR = ",";

    private final SegmentsJsonReader segmentsJsonReader;

    ItinerarySummaryRowMapper(SegmentsJsonReader segmentsJsonReader) {
        this.segmentsJsonReader = segmentsJsonReader;
    }

    @Override
    public ItinerarySummary mapRow(ResultSet row, int rowNumber) throws SQLException {
        List<SegmentSummary> segments = segmentsJsonReader.fromJson(row.getString("segments"));
        return new ItinerarySummary(
                row.getLong("id"),
                row.getString("provider"),
                row.getString("carrier").trim(),
                splitFlightNumbers(row.getString("flight_numbers")),
                row.getString("origin").trim(),
                row.getString("destination").trim(),
                readInstant(row, "departure_time"),
                readInstant(row, "arrival_time"),
                row.getInt("stops"),
                segments,
                row.getBigDecimal("final_price"),
                row.getString("currency").trim());
    }

    private List<String> splitFlightNumbers(String joinedFlightNumbers) {
        List<String> flightNumbers = new ArrayList<>();
        for (String flightNumber : joinedFlightNumbers.split(FLIGHT_NUMBER_SEPARATOR)) {
            flightNumbers.add(flightNumber.trim());
        }
        return flightNumbers;
    }

    private Instant readInstant(ResultSet row, String columnName) throws SQLException {
        OffsetDateTime timestampWithZone = row.getObject(columnName, OffsetDateTime.class);
        return timestampWithZone.toInstant();
    }
}
