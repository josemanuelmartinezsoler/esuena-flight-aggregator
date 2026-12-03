package com.esuena.ingestion.api;

import com.esuena.ingestion.infrastructure.provider.ProviderSampleResponses;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "ingestion.schedule.enabled=false",
        "ingestion.resilience.retry.initial-backoff=10ms",
        "ingestion.markup.alpha-percentage=10",
        "ingestion.markup.beta-percentage=5",
        "ingestion.markup.gamma-percentage=0"
})
@AutoConfigureMockMvc
@Testcontainers
class IngestionApiIntegrationTest {

    @Container
    @ServiceConnection
    private static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    private static final WireMockServer providersWireMock = startProvidersWireMock();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @DynamicPropertySource
    static void pointProvidersToWireMock(DynamicPropertyRegistry registry) {
        registry.add("ingestion.providers.alpha-url", IngestionApiIntegrationTest::alphaUrl);
        registry.add("ingestion.providers.beta-url", IngestionApiIntegrationTest::betaUrl);
        registry.add("ingestion.providers.gamma-url", IngestionApiIntegrationTest::gammaUrl);
    }

    @AfterAll
    static void stopProvidersWireMock() {
        providersWireMock.stop();
    }

    @Test
    void runsAnIngestionStoresTheItinerariesAndPublishesTheEventInPostgres() throws Exception {
        // given

        // when / then
        mockMvc.perform(post("/api/ingestions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("PARTIAL"))
                .andExpect(jsonPath("$.trigger").value("MANUAL"))
                .andExpect(jsonPath("$.providers[0].provider").value("ALPHA"))
                .andExpect(jsonPath("$.providers[0].status").value("OK"))
                .andExpect(jsonPath("$.providers[1].status").value("FAILED"))
                .andExpect(jsonPath("$.providers[1].failureDetail").value("HTTP 500"))
                .andExpect(jsonPath("$.providers[2].status").value("OK"))
                .andExpect(jsonPath("$.itinerariesReceived").value(2))
                .andExpect(jsonPath("$.uniqueItineraries").value(1))
                .andExpect(jsonPath("$.markupPercentageByProvider.ALPHA").value(10))
                .andExpect(jsonPath("$.markupPercentageByProvider.BETA").value(5))
                .andExpect(jsonPath("$.markupPercentageByProvider.GAMMA").value(0));

        Integer appliedMarkupRows = jdbcTemplate.queryForObject("SELECT count(*) FROM applied_markup", Integer.class);
        assertThat(appliedMarkupRows).isEqualTo(3);

        Integer storedRows = jdbcTemplate.queryForObject("SELECT count(*) FROM itinerary", Integer.class);
        assertThat(storedRows).isEqualTo(1);

        String publishedReport = jdbcTemplate.queryForObject(
                "SELECT report::text FROM ingestion_run ORDER BY id DESC LIMIT 1", String.class);
        assertThat(publishedReport).contains("\"outcome\": \"PARTIAL\"").contains("\"provider\": \"BETA\"");

        mockMvc.perform(MockMvcRequestBuilders.get("/api/ingestions/latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("PARTIAL"));

        providersWireMock.verify(getRequestedFor(urlEqualTo("/alpha/flights")));
    }

    private static WireMockServer startProvidersWireMock() {
        WireMockServer wireMockServer = new WireMockServer(WireMockConfiguration.options().dynamicPort());
        wireMockServer.start();
        wireMockServer.stubFor(get(urlEqualTo("/alpha/flights")).willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody(ProviderSampleResponses.ALPHA_JSON)));
        wireMockServer.stubFor(get(urlEqualTo("/beta/flights")).willReturn(aResponse()
                .withStatus(500)
                .withBody("Simulated BETA outage")));
        wireMockServer.stubFor(get(urlEqualTo("/gamma/flights")).willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "text/plain; charset=UTF-8")
                .withBody(ProviderSampleResponses.GAMMA_CSV)));
        return wireMockServer;
    }

    private static String alphaUrl() {
        return providersWireMock.baseUrl() + "/alpha/flights";
    }

    private static String betaUrl() {
        return providersWireMock.baseUrl() + "/beta/flights";
    }

    private static String gammaUrl() {
        return providersWireMock.baseUrl() + "/gamma/flights";
    }
}
