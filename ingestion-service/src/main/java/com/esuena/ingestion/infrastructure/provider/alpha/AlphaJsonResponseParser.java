package com.esuena.ingestion.infrastructure.provider.alpha;

import com.esuena.ingestion.domain.model.AirportCode;
import com.esuena.ingestion.domain.model.CarrierCode;
import com.esuena.ingestion.domain.model.FlightSegment;
import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.Money;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.infrastructure.provider.MalformedProviderResponseException;
import com.esuena.ingestion.infrastructure.provider.MalformedRecordTally;
import com.esuena.ingestion.infrastructure.provider.ProviderResponseParser;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public final class AlphaJsonResponseParser implements ProviderResponseParser {

    private final ObjectMapper objectMapper;

    public AlphaJsonResponseParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public List<Itinerary> parse(InputStream responseBody) throws IOException {
        MalformedRecordTally malformedRecordTally = new MalformedRecordTally(ProviderName.ALPHA);
        try (JsonParser jsonParser = objectMapper.createParser(responseBody)) {
            List<Itinerary> itineraries = readItineraryArray(jsonParser, malformedRecordTally);
            malformedRecordTally.logTotalIfAny();
            return itineraries;
        } catch (JsonProcessingException brokenJson) {
            throw new MalformedProviderResponseException("JSON mal formado: " + brokenJson.getOriginalMessage(), brokenJson);
        }
    }

    private List<Itinerary> readItineraryArray(JsonParser jsonParser, MalformedRecordTally malformedRecordTally)
            throws IOException {
        if (jsonParser.nextToken() != JsonToken.START_ARRAY) {
            throw new MalformedProviderResponseException("A JSON list '[...]' was expected");
        }
        List<Itinerary> itineraries = new ArrayList<>();
        while (jsonParser.nextToken() == JsonToken.START_OBJECT) {
            AlphaItineraryJson itineraryJson = jsonParser.readValueAs(AlphaItineraryJson.class);
            addIfTranslatable(itineraryJson, itineraries, malformedRecordTally);
        }
        return itineraries;
    }

    private void addIfTranslatable(
            AlphaItineraryJson itineraryJson, List<Itinerary> itineraries, MalformedRecordTally malformedRecordTally) {
        try {
            itineraries.add(toItinerary(itineraryJson));
        } catch (RuntimeException invalidRecord) {
            malformedRecordTally.recordSkipped(itineraryJson.id(), invalidRecord);
        }
    }

    private Itinerary toItinerary(AlphaItineraryJson itineraryJson) {
        List<FlightSegment> segments = new ArrayList<>();
        if (itineraryJson.segments() != null) {
            for (AlphaSegmentJson segmentJson : itineraryJson.segments()) {
                segments.add(toFlightSegment(segmentJson));
            }
        }
        return new Itinerary(
                ProviderName.ALPHA,
                CarrierCode.of(itineraryJson.carrier()),
                segments,
                new Money(itineraryJson.totalPrice(), itineraryJson.currency()));
    }

    private FlightSegment toFlightSegment(AlphaSegmentJson segmentJson) {
        return new FlightSegment(
                segmentJson.flightNumber(),
                AirportCode.of(segmentJson.origin()),
                AirportCode.of(segmentJson.destination()),
                Instant.parse(segmentJson.departureTime()),
                Instant.parse(segmentJson.arrivalTime()));
    }
}
