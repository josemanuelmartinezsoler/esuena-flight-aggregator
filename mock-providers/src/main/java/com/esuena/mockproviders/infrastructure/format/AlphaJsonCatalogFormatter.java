package com.esuena.mockproviders.infrastructure.format;

import com.esuena.mockproviders.domain.catalog.FlightSegment;
import com.esuena.mockproviders.domain.catalog.ProviderItinerary;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

@Component
public class AlphaJsonCatalogFormatter implements CatalogFormatter {

    private final ObjectMapper objectMapper;

    public AlphaJsonCatalogFormatter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void writeCatalog(List<ProviderItinerary> itineraries, OutputStream outputStream) throws IOException {
        try (JsonGenerator jsonGenerator = objectMapper.createGenerator(outputStream)) {
            jsonGenerator.disable(JsonGenerator.Feature.AUTO_CLOSE_TARGET);
            jsonGenerator.writeStartArray();
            for (ProviderItinerary itinerary : itineraries) {
                jsonGenerator.writeObject(toAlphaItineraryJson(itinerary));
            }
            jsonGenerator.writeEndArray();
        }
    }

    private AlphaItineraryJson toAlphaItineraryJson(ProviderItinerary itinerary) {
        List<AlphaSegmentJson> segments = new ArrayList<>();
        for (FlightSegment segment : itinerary.segments()) {
            segments.add(toAlphaSegmentJson(segment));
        }
        return new AlphaItineraryJson(
                itinerary.providerItineraryId(),
                itinerary.carrierCode(),
                itinerary.totalPrice(),
                itinerary.currency(),
                segments);
    }

    private AlphaSegmentJson toAlphaSegmentJson(FlightSegment segment) {
        return new AlphaSegmentJson(
                segment.carrierCode(),
                segment.flightNumber(),
                segment.originAirport(),
                segment.destinationAirport(),
                segment.departureTime().toString(),
                segment.arrivalTime().toString());
    }
}
