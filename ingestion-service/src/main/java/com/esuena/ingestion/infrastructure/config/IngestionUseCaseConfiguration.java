package com.esuena.ingestion.infrastructure.config;

import com.esuena.ingestion.application.LatestIngestionReportStore;
import com.esuena.ingestion.application.ParallelProviderFetcher;
import com.esuena.ingestion.application.RunIngestionUseCase;
import com.esuena.ingestion.domain.dedup.ItineraryDeduplicator;
import com.esuena.ingestion.domain.port.FlightProviderClient;
import com.esuena.ingestion.domain.port.IngestionEventPublisher;
import com.esuena.ingestion.domain.port.ItineraryRepository;
import com.esuena.ingestion.domain.pricing.MarkupPolicy;
import com.esuena.ingestion.domain.validation.ConnectionTimeLimits;
import com.esuena.ingestion.domain.validation.ItineraryValidator;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

@Configuration
@EnableConfigurationProperties(IngestionProperties.class)
public class IngestionUseCaseConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    ItineraryValidator itineraryValidator(IngestionProperties properties) {
        ConnectionTimeLimits connectionTimeLimits = new ConnectionTimeLimits(
                properties.connectionRules().minimumConnection(),
                properties.connectionRules().maximumConnection());
        return ItineraryValidator.withStandardRules(connectionTimeLimits);
    }

    @Bean
    ItineraryDeduplicator itineraryDeduplicator() {
        return new ItineraryDeduplicator();
    }

    @Bean
    MarkupPolicy markupPolicy(IngestionProperties properties) {
        return new MarkupPolicy(properties.markupPercentage());
    }

    @Bean
    LatestIngestionReportStore latestIngestionReportStore() {
        return new LatestIngestionReportStore();
    }

    @Bean(destroyMethod = "shutdownNow")
    ExecutorService providerFetchExecutor() {
        ThreadFactory namedVirtualThreads = Thread.ofVirtual().name("provider-fetch-", 0).factory();
        return Executors.newThreadPerTaskExecutor(namedVirtualThreads);
    }

    @Bean
    ParallelProviderFetcher parallelProviderFetcher(
            @Qualifier("alphaFlightProviderClient") FlightProviderClient alphaClient,
            @Qualifier("betaFlightProviderClient") FlightProviderClient betaClient,
            @Qualifier("gammaFlightProviderClient") FlightProviderClient gammaClient,
            @Qualifier("providerFetchExecutor") ExecutorService providerFetchExecutor,
            IngestionProperties properties) {
        List<FlightProviderClient> clientsInFixedOrder = List.of(alphaClient, betaClient, gammaClient);
        return new ParallelProviderFetcher(clientsInFixedOrder, providerFetchExecutor, properties.providerWaitDeadline());
    }

    @Bean
    RunIngestionUseCase runIngestionUseCase(
            ParallelProviderFetcher parallelProviderFetcher,
            ItineraryValidator itineraryValidator,
            ItineraryDeduplicator itineraryDeduplicator,
            MarkupPolicy markupPolicy,
            ItineraryRepository itineraryRepository,
            IngestionEventPublisher ingestionEventPublisher,
            LatestIngestionReportStore latestIngestionReportStore,
            Clock clock) {
        return new RunIngestionUseCase(
                parallelProviderFetcher,
                itineraryValidator,
                itineraryDeduplicator,
                markupPolicy,
                itineraryRepository,
                ingestionEventPublisher,
                latestIngestionReportStore,
                clock);
    }
}
