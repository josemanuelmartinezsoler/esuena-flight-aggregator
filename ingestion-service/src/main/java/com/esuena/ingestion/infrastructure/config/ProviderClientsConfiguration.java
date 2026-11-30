package com.esuena.ingestion.infrastructure.config;

import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.domain.port.FlightProviderClient;
import com.esuena.ingestion.infrastructure.provider.HttpFlightProviderClient;
import com.esuena.ingestion.infrastructure.provider.ProviderResponseParser;
import com.esuena.ingestion.infrastructure.provider.alpha.AlphaJsonResponseParser;
import com.esuena.ingestion.infrastructure.provider.beta.BetaXmlResponseParser;
import com.esuena.ingestion.infrastructure.provider.gamma.GammaCsvResponseParser;
import com.esuena.ingestion.infrastructure.resilience.ResilientFlightProviderClientFactory;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

@Configuration
public class ProviderClientsConfiguration {

    @Bean
    HttpClient providerHttpClient() {
        return HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(2))
                .build();
    }

    @Bean(destroyMethod = "shutdownNow")
    ExecutorService timeLimitedCallExecutor() {
        ThreadFactory namedVirtualThreads = Thread.ofVirtual().name("provider-call-", 0).factory();
        return Executors.newThreadPerTaskExecutor(namedVirtualThreads);
    }

    @Bean
    ResilientFlightProviderClientFactory resilientFlightProviderClientFactory(
            IngestionProperties properties,
            @Qualifier("timeLimitedCallExecutor") ExecutorService timeLimitedCallExecutor) {
        return new ResilientFlightProviderClientFactory(properties.resilience(), timeLimitedCallExecutor);
    }

    @Bean
    FlightProviderClient alphaFlightProviderClient(
            HttpClient providerHttpClient, ObjectMapper objectMapper,
            IngestionProperties properties, ResilientFlightProviderClientFactory resilienceFactory) {
        return createProtectedClient(ProviderName.ALPHA, properties.providers().alphaUrl(),
                new AlphaJsonResponseParser(objectMapper), providerHttpClient, properties, resilienceFactory);
    }

    @Bean
    FlightProviderClient betaFlightProviderClient(
            HttpClient providerHttpClient,
            IngestionProperties properties, ResilientFlightProviderClientFactory resilienceFactory) {
        return createProtectedClient(ProviderName.BETA, properties.providers().betaUrl(),
                new BetaXmlResponseParser(), providerHttpClient, properties, resilienceFactory);
    }

    @Bean
    FlightProviderClient gammaFlightProviderClient(
            HttpClient providerHttpClient,
            IngestionProperties properties, ResilientFlightProviderClientFactory resilienceFactory) {
        return createProtectedClient(ProviderName.GAMMA, properties.providers().gammaUrl(),
                new GammaCsvResponseParser(), providerHttpClient, properties, resilienceFactory);
    }

    private FlightProviderClient createProtectedClient(
            ProviderName provider, URI catalogUri, ProviderResponseParser responseParser,
            HttpClient providerHttpClient, IngestionProperties properties,
            ResilientFlightProviderClientFactory resilienceFactory) {
        HttpFlightProviderClient unprotectedClient = new HttpFlightProviderClient(
                provider, catalogUri, providerHttpClient, responseParser,
                properties.resilience().timeLimit());
        return resilienceFactory.protect(unprotectedClient);
    }
}
