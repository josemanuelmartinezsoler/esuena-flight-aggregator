package com.esuena.ingestion.infrastructure.provider;

import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.ProviderName;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

public final class ParsedItineraryAssertions {

    private ParsedItineraryAssertions() {
    }

    public static void assertIsTheMadridToAmsterdamSample(Itinerary itinerary, ProviderName expectedProvider) {
        assertThat(itinerary.provider()).isEqualTo(expectedProvider);
        assertThat(itinerary.carrier().value()).isEqualTo("AF");
        assertThat(itinerary.basePrice().amount()).isEqualByComparingTo(new BigDecimal("123.45"));
        assertThat(itinerary.basePrice().currency()).isEqualTo("EUR");
        assertThat(itinerary.flightNumbers()).containsExactly("AF1001", "AF1240");
        assertThat(itinerary.origin().value()).isEqualTo("MAD");
        assertThat(itinerary.destination().value()).isEqualTo("AMS");
        assertThat(itinerary.departureTime()).isEqualTo(Instant.parse("2026-12-01T08:30:00Z"));
        assertThat(itinerary.arrivalTime()).isEqualTo(Instant.parse("2026-12-01T13:20:00Z"));
        List<Instant> departureTimes = itinerary.departureTimes();
        assertThat(departureTimes).containsExactly(
                Instant.parse("2026-12-01T08:30:00Z"), Instant.parse("2026-12-01T12:00:00Z"));
    }
}
