package com.esuena.ingestion.application;

import com.esuena.ingestion.domain.dedup.ItineraryDeduplicator;
import com.esuena.ingestion.domain.port.FlightProviderClient;
import com.esuena.ingestion.domain.pricing.MarkupPolicy;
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
    public final RunIngestionUseCase useCase;

    public IngestionUseCaseTestAssembly(List<FlightProviderClient> providerClients, ExecutorService executor) {
        ParallelProviderFetcher fetcher = new ParallelProviderFetcher(providerClients, executor, Duration.ofSeconds(20));
        this.useCase = new RunIngestionUseCase(
                fetcher,
                ItineraryValidator.withStandardRules(ConnectionTimeLimits.STANDARD),
                new ItineraryDeduplicator(),
                new MarkupPolicy(MarkupPolicy.DEFAULT_MARKUP_PERCENTAGE),
                repository,
                eventPublisher,
                latestReportStore,
                Clock.systemUTC());
    }
}
