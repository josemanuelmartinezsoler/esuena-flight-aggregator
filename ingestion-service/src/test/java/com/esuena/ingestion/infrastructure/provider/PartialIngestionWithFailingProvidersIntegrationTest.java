package com.esuena.ingestion.infrastructure.provider;

import com.esuena.ingestion.application.IngestionReport;
import com.esuena.ingestion.application.IngestionTrigger;
import com.esuena.ingestion.application.IngestionUseCaseTestAssembly;
import com.esuena.ingestion.domain.ingestion.IngestionCompleted;
import com.esuena.ingestion.domain.ingestion.IngestionOutcome;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.domain.port.FlightProviderClient;
import com.esuena.ingestion.domain.provider.ProviderFetchResult;
import com.esuena.ingestion.domain.provider.ProviderFetchStatus;
import com.esuena.ingestion.infrastructure.provider.alpha.AlphaJsonResponseParser;
import com.esuena.ingestion.infrastructure.provider.beta.BetaXmlResponseParser;
import com.esuena.ingestion.infrastructure.provider.gamma.GammaCsvResponseParser;
import com.esuena.ingestion.infrastructure.resilience.ResilientFlightProviderClientFactory;
import com.esuena.ingestion.infrastructure.resilience.TestResilienceSettings;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

class PartialIngestionWithFailingProvidersIntegrationTest {

    private static final Duration TEST_TIME_LIMIT = Duration.ofMillis(500);
    private static final int ALPHA_DELAY_MILLIS = 2000;

    private static final WireMockServer providersWireMock =
            new WireMockServer(WireMockConfiguration.options().dynamicPort());

    private final ExecutorService virtualThreadExecutor = Executors.newVirtualThreadPerTaskExecutor();
    private final HttpClient httpClient = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    @BeforeAll
    static void startWireMock() {
        providersWireMock.start();
    }

    @AfterAll
    static void stopWireMock() {
        providersWireMock.stop();
    }

    @AfterEach
    void stopExecutor() {
        virtualThreadExecutor.shutdownNow();
    }

    @Test
    void finishesWithPartialResultsAndReportsTimeoutAndFailedForTheBrokenProviders() {
        // given
        stubAlphaSlowerThanItsTimeLimit();
        stubBetaAlwaysAnsweringHttp500();
        stubGammaAnsweringNormally();
        IngestionUseCaseTestAssembly assembly = new IngestionUseCaseTestAssembly(createProtectedClients(), virtualThreadExecutor);

        // when
        IngestionReport report = assembly.useCase.runIngestion(IngestionTrigger.MANUAL);

        // then
        assertThat(report.outcome()).isEqualTo(IngestionOutcome.PARTIAL);
        assertThat(statusOf(ProviderName.ALPHA, report.providerResults())).isEqualTo(ProviderFetchStatus.TIMEOUT);
        assertThat(statusOf(ProviderName.BETA, report.providerResults())).isEqualTo(ProviderFetchStatus.FAILED);
        assertThat(statusOf(ProviderName.GAMMA, report.providerResults())).isEqualTo(ProviderFetchStatus.OK);
        assertThat(report.uniqueItineraries()).isEqualTo(1);
        assertThat(assembly.repository.savedItineraries()).hasSize(1);

        providersWireMock.verify(3, getRequestedFor(urlEqualTo("/beta/flights")));
        providersWireMock.verify(1, getRequestedFor(urlEqualTo("/alpha/flights")));

        IngestionCompleted event = assembly.eventPublisher.publishedEvents().get(0);
        assertThat(event.outcome()).isEqualTo(IngestionOutcome.PARTIAL);
        assertThat(statusOf(ProviderName.ALPHA, event.providerResults())).isEqualTo(ProviderFetchStatus.TIMEOUT);
        assertThat(statusOf(ProviderName.BETA, event.providerResults())).isEqualTo(ProviderFetchStatus.FAILED);
    }

    private void stubAlphaSlowerThanItsTimeLimit() {
        providersWireMock.stubFor(get(urlEqualTo("/alpha/flights")).willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody(ProviderSampleResponses.ALPHA_JSON)
                .withFixedDelay(ALPHA_DELAY_MILLIS)));
    }

    private void stubBetaAlwaysAnsweringHttp500() {
        providersWireMock.stubFor(get(urlEqualTo("/beta/flights")).willReturn(aResponse()
                .withStatus(500)
                .withBody("Simulated BETA outage, please retry later")));
    }

    private void stubGammaAnsweringNormally() {
        providersWireMock.stubFor(get(urlEqualTo("/gamma/flights")).willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "text/plain; charset=UTF-8")
                .withBody(ProviderSampleResponses.GAMMA_CSV)));
    }

    private List<FlightProviderClient> createProtectedClients() {
        ResilientFlightProviderClientFactory resilienceFactory = new ResilientFlightProviderClientFactory(
                TestResilienceSettings.withTimeLimit(TEST_TIME_LIMIT), virtualThreadExecutor);
        return List.of(
                resilienceFactory.protect(httpClientFor(ProviderName.ALPHA, "/alpha/flights",
                        new AlphaJsonResponseParser(new ObjectMapper()))),
                resilienceFactory.protect(httpClientFor(ProviderName.BETA, "/beta/flights", new BetaXmlResponseParser())),
                resilienceFactory.protect(httpClientFor(ProviderName.GAMMA, "/gamma/flights", new GammaCsvResponseParser())));
    }

    private HttpFlightProviderClient httpClientFor(ProviderName provider, String path, ProviderResponseParser parser) {
        URI catalogUri = URI.create(providersWireMock.baseUrl() + path);
        return new HttpFlightProviderClient(provider, catalogUri, httpClient, parser, Duration.ofSeconds(5));
    }

    private static ProviderFetchStatus statusOf(ProviderName provider, List<ProviderFetchResult> providerResults) {
        for (ProviderFetchResult providerResult : providerResults) {
            if (providerResult.provider() == provider) {
                return providerResult.status();
            }
        }
        throw new AssertionError("No result for provider " + provider);
    }
}
