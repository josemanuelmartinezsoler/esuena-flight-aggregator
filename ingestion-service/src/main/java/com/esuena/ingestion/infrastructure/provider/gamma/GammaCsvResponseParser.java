package com.esuena.ingestion.infrastructure.provider.gamma;

import com.esuena.ingestion.domain.model.AirportCode;
import com.esuena.ingestion.domain.model.CarrierCode;
import com.esuena.ingestion.domain.model.FlightSegment;
import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.Money;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.infrastructure.provider.MalformedProviderResponseException;
import com.esuena.ingestion.infrastructure.provider.MalformedRecordTally;
import com.esuena.ingestion.infrastructure.provider.ProviderResponseParser;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public final class GammaCsvResponseParser implements ProviderResponseParser {

    private static final String FIELD_SEPARATOR = ",";
    private static final Pattern SEGMENT_VALUE_SEPARATOR = Pattern.compile(Pattern.quote("|"));

    private static final String ITINERARY_ID = "itinerary_id";
    private static final String CARRIER = "carrier";
    private static final String TOTAL_PRICE = "total_price";
    private static final String CURRENCY = "currency";
    private static final String FLIGHT_NUMBERS = "flight_numbers";
    private static final String ORIGINS = "origins";
    private static final String DESTINATIONS = "destinations";
    private static final String DEPARTURES = "departures_utc";
    private static final String ARRIVALS = "arrivals_utc";
    private static final List<String> REQUIRED_COLUMNS = List.of(
            ITINERARY_ID, CARRIER, TOTAL_PRICE, CURRENCY, FLIGHT_NUMBERS, ORIGINS, DESTINATIONS, DEPARTURES, ARRIVALS);

    @Override
    public List<Itinerary> parse(InputStream responseBody) throws IOException {
        MalformedRecordTally malformedRecordTally = new MalformedRecordTally(ProviderName.GAMMA);
        BufferedReader lineReader = new BufferedReader(new InputStreamReader(responseBody, StandardCharsets.UTF_8));

        String headerLine = lineReader.readLine();
        if (headerLine == null) {
            throw new MalformedProviderResponseException("Empty CSV response: the header is missing");
        }
        Map<String, Integer> columnIndexByName = readColumnIndexes(headerLine);

        List<Itinerary> itineraries = new ArrayList<>();
        int lineNumber = 1;
        String line = lineReader.readLine();
        while (line != null) {
            lineNumber = lineNumber + 1;
            if (!line.isBlank()) {
                addIfTranslatable(line, lineNumber, columnIndexByName, itineraries, malformedRecordTally);
            }
            line = lineReader.readLine();
        }
        malformedRecordTally.logTotalIfAny();
        return itineraries;
    }

    private Map<String, Integer> readColumnIndexes(String headerLine) {
        String[] columnNames = headerLine.split(FIELD_SEPARATOR, -1);
        Map<String, Integer> columnIndexByName = new HashMap<>();
        for (int columnIndex = 0; columnIndex < columnNames.length; columnIndex++) {
            columnIndexByName.put(columnNames[columnIndex].trim(), columnIndex);
        }
        for (String requiredColumn : REQUIRED_COLUMNS) {
            if (!columnIndexByName.containsKey(requiredColumn)) {
                throw new MalformedProviderResponseException("Missing column '" + requiredColumn + "' in the CSV header");
            }
        }
        return columnIndexByName;
    }

    private void addIfTranslatable(String line, int lineNumber, Map<String, Integer> columnIndexByName,
                                   List<Itinerary> itineraries, MalformedRecordTally malformedRecordTally) {
        try {
            GammaCsvRow row = GammaCsvRow.split(line, columnIndexByName);
            itineraries.add(toItinerary(row));
        } catch (RuntimeException invalidLine) {
            malformedRecordTally.recordSkipped("on line " + lineNumber, invalidLine);
        }
    }

    private Itinerary toItinerary(GammaCsvRow row) {
        String[] flightNumbers = splitSegmentValues(row.value(FLIGHT_NUMBERS));
        String[] origins = splitSegmentValues(row.value(ORIGINS));
        String[] destinations = splitSegmentValues(row.value(DESTINATIONS));
        String[] departures = splitSegmentValues(row.value(DEPARTURES));
        String[] arrivals = splitSegmentValues(row.value(ARRIVALS));
        requireSameSegmentCount(flightNumbers, origins, destinations, departures, arrivals);

        List<FlightSegment> segments = new ArrayList<>();
        for (int segmentIndex = 0; segmentIndex < flightNumbers.length; segmentIndex++) {
            segments.add(new FlightSegment(
                    flightNumbers[segmentIndex],
                    AirportCode.of(origins[segmentIndex]),
                    AirportCode.of(destinations[segmentIndex]),
                    Instant.parse(departures[segmentIndex]),
                    Instant.parse(arrivals[segmentIndex])));
        }
        return new Itinerary(
                ProviderName.GAMMA,
                CarrierCode.of(row.value(CARRIER)),
                segments,
                new Money(new BigDecimal(row.value(TOTAL_PRICE)), row.value(CURRENCY)));
    }

    private String[] splitSegmentValues(String joinedValues) {
        if (joinedValues.isEmpty()) {
            return new String[0];
        }
        return SEGMENT_VALUE_SEPARATOR.split(joinedValues, -1);
    }

    private void requireSameSegmentCount(String[] flightNumbers, String[]... otherSegmentColumns) {
        for (String[] otherColumn : otherSegmentColumns) {
            if (otherColumn.length != flightNumbers.length) {
                throw new IllegalArgumentException("The leg columns do not have the same number of values");
            }
        }
    }
}
