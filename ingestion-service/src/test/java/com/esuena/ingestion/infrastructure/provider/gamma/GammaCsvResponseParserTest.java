package com.esuena.ingestion.infrastructure.provider.gamma;

import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.infrastructure.provider.MalformedProviderResponseException;
import com.esuena.ingestion.infrastructure.provider.ParsedItineraryAssertions;
import com.esuena.ingestion.infrastructure.provider.ProviderSampleResponses;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GammaCsvResponseParserTest {

    private final GammaCsvResponseParser parser = new GammaCsvResponseParser();

    @Test
    void translatesTheCommaSeparatedStreamOfMockGammaIntoDomainItineraries() throws IOException {
        // given
        InputStream responseBody = asStream(ProviderSampleResponses.GAMMA_CSV);

        // when
        List<Itinerary> itineraries = parser.parse(responseBody);

        // then
        assertThat(itineraries).hasSize(1);
        ParsedItineraryAssertions.assertIsTheMadridToAmsterdamSample(itineraries.get(0), ProviderName.GAMMA);
    }

    @Test
    void skipsALineWithMissingColumnsButKeepsTheRest() throws IOException {
        // given
        String csvWithBrokenLine = ProviderSampleResponses.GAMMA_CSV_HEADER + "\n"
                + "GAMMA-000000,IB,50.00\n"
                + ProviderSampleResponses.GAMMA_CSV_SAMPLE_LINE + "\n";

        // when
        List<Itinerary> itineraries = parser.parse(asStream(csvWithBrokenLine));

        // then
        assertThat(itineraries).hasSize(1);
        ParsedItineraryAssertions.assertIsTheMadridToAmsterdamSample(itineraries.get(0), ProviderName.GAMMA);
    }

    @Test
    void findsColumnsByHeaderNameEvenIfGammaReordersThem() throws IOException {
        // given
        String reorderedCsv = "itinerary_id,carrier,flight_numbers,origins,destinations,departures_utc,arrivals_utc,"
                + "total_price,currency\n"
                + "GAMMA-000001,AF,AF1001|AF1240,MAD|CDG,CDG|AMS,2026-12-01T08:30:00Z|2026-12-01T12:00:00Z,"
                + "2026-12-01T10:35:00Z|2026-12-01T13:20:00Z,123.45,EUR\n";

        // when
        List<Itinerary> itineraries = parser.parse(asStream(reorderedCsv));

        // then
        assertThat(itineraries).hasSize(1);
        ParsedItineraryAssertions.assertIsTheMadridToAmsterdamSample(itineraries.get(0), ProviderName.GAMMA);
    }

    @Test
    void failsTheWholeResponseWhenARequiredColumnIsMissingFromTheHeader() {
        // given
        InputStream withoutPriceColumn = asStream("itinerary_id,carrier\nGAMMA-1,AF\n");

        // when / then
        assertThatThrownBy(() -> parser.parse(withoutPriceColumn))
                .isInstanceOf(MalformedProviderResponseException.class);
    }

    private static InputStream asStream(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }
}
