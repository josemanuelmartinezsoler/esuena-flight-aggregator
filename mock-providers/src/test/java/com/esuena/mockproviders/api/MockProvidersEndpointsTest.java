package com.esuena.mockproviders.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "mock.itineraries-per-provider=25",
                "mock.alpha.min-latency-ms=0", "mock.alpha.max-latency-ms=0", "mock.alpha.error-rate=1.0",
                "mock.beta.min-latency-ms=0", "mock.beta.max-latency-ms=0", "mock.beta.error-rate=0.0",
                "mock.gamma.min-latency-ms=0", "mock.gamma.max-latency-ms=0", "mock.gamma.error-rate=0.0"
        })
class MockProvidersEndpointsTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void alphaRespondsWithInternalServerErrorWhenItsErrorRateIsOne() {
        // when
        ResponseEntity<String> response = restTemplate.getForEntity("/alpha/flights", String.class);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).contains("ALPHA");
    }

    @Test
    void betaRespondsWithNestedXmlContainingTheWholeCatalog() {
        // when
        ResponseEntity<String> response = restTemplate.getForEntity("/beta/flights", String.class);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getContentType().isCompatibleWith(MediaType.APPLICATION_XML)).isTrue();
        assertThat(response.getBody()).contains("<Itineraries count=\"25\">");
        assertThat(response.getBody()).contains("<Segments><Segment sequence=\"1\"><Carrier><Code>");
    }

    @Test
    void gammaStreamsTheHeaderAndOneCsvLinePerItinerary() {
        // when
        ResponseEntity<String> response = restTemplate.getForEntity("/gamma/flights", String.class);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getContentType().isCompatibleWith(MediaType.TEXT_PLAIN)).isTrue();
        String[] lines = response.getBody().split("\n");
        assertThat(lines).hasSize(1 + 25);
        assertThat(lines[1]).startsWith("GAMMA-000001,");
    }

    @Test
    void healthEndpointReportsUp() {
        // when
        ResponseEntity<String> response = restTemplate.getForEntity("/actuator/health", String.class);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("\"status\":\"UP\"");
    }
}
