package com.esuena.ingestion.infrastructure.config;

import com.esuena.ingestion.application.IngestionLock;
import com.esuena.ingestion.application.LatestIngestionReportStore;
import com.esuena.ingestion.application.ParallelProviderFetcher;
import com.esuena.ingestion.application.RepriceStoredItinerariesUseCase;
import com.esuena.ingestion.application.RunIngestionUseCase;
import com.esuena.ingestion.domain.dedup.ItineraryDeduplicator;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.domain.port.FlightProviderClient;
import com.esuena.ingestion.domain.port.IngestionEventPublisher;
import com.esuena.ingestion.domain.port.ItineraryRepository;
import com.esuena.ingestion.domain.pricing.MarkupPolicy;
import com.esuena.ingestion.domain.pricing.ProviderMarkupPolicies;
import com.esuena.ingestion.domain.validation.ConnectionTimeLimits;
import com.esuena.ingestion.domain.validation.ItineraryValidator;
import com.esuena.ingestion.infrastructure.config.IngestionProperties.ProviderMarkups;
import com.esuena.ingestion.infrastructure.pricing.StartupRepricingRunner;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.util.List;
import java.util.Map;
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
    ProviderMarkupPolicies providerMarkupPolicies(IngestionProperties properties) {
        ProviderMarkups markups = properties.markup();
        return new ProviderMarkupPolicies(Map.of(
                ProviderName.ALPHA, new MarkupPolicy(markups.alphaPercentage()),
                ProviderName.BETA, new MarkupPolicy(markups.betaPercentage()),
                ProviderName.GAMMA, new MarkupPolicy(markups.gammaPercentage())));
    }

    @Bean
    IngestionLock ingestionLock() {
        return new IngestionLock();
    }

    @Bean
    RepriceStoredItinerariesUseCase repriceStoredItinerariesUseCase(
            IngestionLock ingestionLock,
            ItineraryRepository itineraryRepository,
            ProviderMarkupPolicies providerMarkupPolicies) {
        return new RepriceStoredItinerariesUseCase(ingestionLock, itineraryRepository, providerMarkupPolicies);
    }

    // Runs before the first scheduled ingestion, so stored prices never mix two markups for long.
    @Bean
    StartupRepricingRunner startupRepricingRunner(RepriceStoredItinerariesUseCase repriceStoredItinerariesUseCase) {
        return new StartupRepricingRunner(repriceStoredItinerariesUseCase);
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
            ProviderMarkupPolicies providerMarkupPolicies,
            ItineraryRepository itineraryRepository,
            IngestionEventPublisher ingestionEventPublisher,
            LatestIngestionReportStore latestIngestionReportStore,
            IngestionLock ingestionLock,
            Clock clock) {
        return new RunIngestionUseCase(
                parallelProviderFetcher,
                itineraryValidator,
                itineraryDeduplicator,
                providerMarkupPolicies,
                itineraryRepository,
                ingestionEventPublisher,
                latestIngestionReportStore,
                ingestionLock,
                clock);
    }
}
