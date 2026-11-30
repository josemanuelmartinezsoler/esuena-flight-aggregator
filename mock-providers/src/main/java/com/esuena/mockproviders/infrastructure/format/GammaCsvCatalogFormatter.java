package com.esuena.mockproviders.infrastructure.format;

import com.esuena.mockproviders.domain.catalog.FlightSegment;
import com.esuena.mockproviders.domain.catalog.ProviderItinerary;
import org.springframework.stereotype.Component;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Component
public class GammaCsvCatalogFormatter implements CatalogFormatter {

    public static final String HEADER_LINE =
            "itinerary_id,carrier,total_price,currency,flight_numbers,origins,destinations,departures_utc,arrivals_utc";

    private static final String FIELD_SEPARATOR = ",";
    private static final String SEGMENT_VALUE_SEPARATOR = "|";
    private static final int LINES_PER_FLUSH = 100;

    @Override
    public void writeCatalog(List<ProviderItinerary> itineraries, OutputStream outputStream) throws IOException {
        Writer csvWriter = new BufferedWriter(new OutputStreamWriter(outputStream, StandardCharsets.UTF_8));
        writeLine(HEADER_LINE, csvWriter);

        int linesSinceLastFlush = 0;
        for (ProviderItinerary itinerary : itineraries) {
            writeLine(toCsvLine(itinerary), csvWriter);
            linesSinceLastFlush = linesSinceLastFlush + 1;
            if (linesSinceLastFlush == LINES_PER_FLUSH) {
                csvWriter.flush();
                linesSinceLastFlush = 0;
            }
        }
        csvWriter.flush();
    }

    private String toCsvLine(ProviderItinerary itinerary) {
        StringBuilder flightNumbers = new StringBuilder();
        StringBuilder origins = new StringBuilder();
        StringBuilder destinations = new StringBuilder();
        StringBuilder departures = new StringBuilder();
        StringBuilder arrivals = new StringBuilder();

        boolean isFirstSegment = true;
        for (FlightSegment segment : itinerary.segments()) {
            if (!isFirstSegment) {
                flightNumbers.append(SEGMENT_VALUE_SEPARATOR);
                origins.append(SEGMENT_VALUE_SEPARATOR);
                destinations.append(SEGMENT_VALUE_SEPARATOR);
                departures.append(SEGMENT_VALUE_SEPARATOR);
                arrivals.append(SEGMENT_VALUE_SEPARATOR);
            }
            flightNumbers.append(segment.flightNumber());
            origins.append(segment.originAirport());
            destinations.append(segment.destinationAirport());
            departures.append(segment.departureTime());
            arrivals.append(segment.arrivalTime());
            isFirstSegment = false;
        }

        return String.join(FIELD_SEPARATOR,
                itinerary.providerItineraryId(),
                itinerary.carrierCode(),
                itinerary.totalPrice().toPlainString(),
                itinerary.currency(),
                flightNumbers,
                origins,
                destinations,
                departures,
                arrivals);
    }

    private void writeLine(String line, Writer csvWriter) throws IOException {
        csvWriter.write(line);
        csvWriter.write('\n');
    }
}
