package com.esuena.mockproviders.infrastructure.format;

import com.esuena.mockproviders.domain.ProviderName;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AlphaJsonCatalogFormatterTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void writesARawJsonListWithOneObjectPerItinerary() throws IOException {
        // given
        AlphaJsonCatalogFormatter formatter = new AlphaJsonCatalogFormatter(objectMapper);
        ByteArrayOutputStream responseBody = new ByteArrayOutputStream();

        // when
        formatter.writeCatalog(List.of(SampleItineraries.madridToAmsterdamViaParis(ProviderName.ALPHA)), responseBody);

        // then
        JsonNode json = objectMapper.readTree(responseBody.toByteArray());
        assertThat(json.isArray()).isTrue();
        assertThat(json).hasSize(1);
        JsonNode itinerary = json.get(0);
        assertThat(itinerary.get("id").asText()).isEqualTo("ALPHA-000001");
        assertThat(itinerary.get("carrier").asText()).isEqualTo("AF");
        assertThat(itinerary.get("totalPrice").decimalValue()).isEqualByComparingTo("123.45");
        assertThat(itinerary.get("currency").asText()).isEqualTo("EUR");
        JsonNode secondSegment = itinerary.get("segments").get(1);
        assertThat(secondSegment.get("flightNumber").asText()).isEqualTo("AF1240");
        assertThat(secondSegment.get("origin").asText()).isEqualTo("CDG");
        assertThat(secondSegment.get("destination").asText()).isEqualTo("AMS");
        assertThat(secondSegment.get("departureTime").asText()).isEqualTo("2026-12-01T12:00:00Z");
    }
}
