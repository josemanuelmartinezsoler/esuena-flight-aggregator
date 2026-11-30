package com.esuena.mockproviders.infrastructure.format;

import com.esuena.mockproviders.domain.ProviderName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GammaCsvCatalogFormatterTest {

    @Test
    void writesTheHeaderFollowedByOneCommaSeparatedLinePerItinerary() throws IOException {
        // given
        GammaCsvCatalogFormatter formatter = new GammaCsvCatalogFormatter();
        ByteArrayOutputStream responseBody = new ByteArrayOutputStream();

        // when
        formatter.writeCatalog(List.of(SampleItineraries.madridToAmsterdamViaParis(ProviderName.GAMMA)), responseBody);

        // then
        String[] lines = responseBody.toString(StandardCharsets.UTF_8).split("\n");
        assertThat(lines).hasSize(2);
        assertThat(lines[0]).isEqualTo(GammaCsvCatalogFormatter.HEADER_LINE);
        assertThat(lines[1]).isEqualTo("GAMMA-000001,AF,123.45,EUR,AF1001|AF1240,MAD|CDG,CDG|AMS,"
                + "2026-12-01T08:30:00Z|2026-12-01T12:00:00Z,2026-12-01T10:35:00Z|2026-12-01T13:20:00Z");
    }
}
