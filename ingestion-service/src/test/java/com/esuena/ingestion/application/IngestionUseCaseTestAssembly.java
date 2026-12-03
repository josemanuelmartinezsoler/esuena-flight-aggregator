package com.esuena.ingestion.application;

import com.esuena.ingestion.domain.TestProviderMarkups;
import com.esuena.ingestion.domain.dedup.ItineraryDeduplicator;
import com.esuena.ingestion.domain.port.FlightProviderClient;
import com.esuena.ingestion.domain.pricing.ProviderMarkupPolicies;
import com.esuena.ingestion.domain.validation.ConnectionTimeLimits;
import com.esuena.ingestion.domain.validation.ItineraryValidator;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutorService;

public final class IngestionUseCaseTestAssembly {

    public final InMemoryItineraryRepository repository = new InMemoryItineraryRepository();
    public final RecordingEventPublisher eventPublisher = new RecordingEventPublisher();
    public final LatestIngestionReportStore latestReportStore = new LatestIngestionReportStore();
    public final IngestionLock ingestionLock = new IngestionLock();
    public final RunIngestionUseCase useCase;

    public IngestionUseCaseTestAssembly(List<FlightProviderClient> providerClients, ExecutorService executor) {
        this(providerClients, executor, TestProviderMarkups.fivePercentForEveryProvider());
    }

    public IngestionUseCaseTestAssembly(
            List<FlightProviderClient> providerClients,
            ExecutorService executor,
            ProviderMarkupPolicies providerMarkupPolicies) {
        ParallelProviderFetcher fetcher = new ParallelProviderFetcher(providerClients, executor, Duration.ofSeconds(20));
        this.useCase = new RunIngestionUseCase(
                fetcher,
                ItineraryValidator.withStandardRules(ConnectionTimeLimits.STANDARD),
                new ItineraryDeduplicator(),
                providerMarkupPolicies,
                repository,
                eventPublisher,
                latestReportStore,
                ingestionLock,
                Clock.systemUTC());
    }
}
