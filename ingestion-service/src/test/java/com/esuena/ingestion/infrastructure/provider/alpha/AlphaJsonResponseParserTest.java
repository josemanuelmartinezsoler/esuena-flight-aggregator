package com.esuena.ingestion.infrastructure.provider.alpha;

import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.infrastructure.provider.MalformedProviderResponseException;
import com.esuena.ingestion.infrastructure.provider.ParsedItineraryAssertions;
import com.esuena.ingestion.infrastructure.provider.ProviderSampleResponses;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AlphaJsonResponseParserTest {

    private final AlphaJsonResponseParser parser = new AlphaJsonResponseParser(new ObjectMapper());

    @Test
    void translatesTheRawJsonListOfMockAlphaIntoDomainItineraries() throws IOException {
        // given
        InputStream responseBody = asStream(ProviderSampleResponses.ALPHA_JSON);

        // when
        List<Itinerary> itineraries = parser.parse(responseBody);

        // then
        assertThat(itineraries).hasSize(1);
        ParsedItineraryAssertions.assertIsTheMadridToAmsterdamSample(itineraries.get(0), ProviderName.ALPHA);
    }

    @Test
    void skipsARecordWithAnInvalidAirportButKeepsTheRest() throws IOException {
        // given
        String jsonWithOneBrokenRecord = "[" + brokenItineraryJson() + "," + ProviderSampleResponses.ALPHA_JSON.substring(1);

        // when
        List<Itinerary> itineraries = parser.parse(asStream(jsonWithOneBrokenRecord));

        // then
        assertThat(itineraries).hasSize(1);
        ParsedItineraryAssertions.assertIsTheMadridToAmsterdamSample(itineraries.get(0), ProviderName.ALPHA);
    }

    @Test
    void failsTheWholeResponseWhenItIsNotAJsonList() {
        // given
        InputStream notAList = asStream("{\"error\":\"oops\"}");

        // when / then
        assertThatThrownBy(() -> parser.parse(notAList)).isInstanceOf(MalformedProviderResponseException.class);
    }

    private static String brokenItineraryJson() {
        return """
                {"id":"ALPHA-000000","carrier":"IB","totalPrice":50.00,"currency":"EUR","segments":[\
                {"carrier":"IB","flightNumber":"IB1","origin":"MADRID","destination":"BCN",\
                "departureTime":"2026-12-01T08:30:00Z","arrivalTime":"2026-12-01T09:40:00Z"}]}""";
    }

    private static InputStream asStream(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }
}
