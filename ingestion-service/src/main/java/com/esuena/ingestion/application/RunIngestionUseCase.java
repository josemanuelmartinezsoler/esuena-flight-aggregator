package com.esuena.ingestion.application;

import com.esuena.ingestion.domain.dedup.ItineraryDeduplicator;
import com.esuena.ingestion.domain.ingestion.IngestionOutcome;
import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.PricedItinerary;
import com.esuena.ingestion.domain.port.IngestionEventPublisher;
import com.esuena.ingestion.domain.port.ItineraryRepository;
import com.esuena.ingestion.domain.pricing.MarkupPolicy;
import com.esuena.ingestion.domain.provider.ProviderFetchResult;
import com.esuena.ingestion.domain.validation.ItineraryValidator;
import com.esuena.ingestion.domain.validation.ValidationOutcome;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantLock;

// Ingestion pipeline: fetch (parallel) -> validate -> dedup -> markup -> upsert -> publish event.
// Validate BEFORE dedup: otherwise a broken-but-cheap offer could win and hide the good one.
// Plain Java (no Spring) so it can be unit-tested with fake providers and repositories.
public final class RunIngestionUseCase {

    private static final Logger log = LoggerFactory.getLogger(RunIngestionUseCase.class);

    private final ParallelProviderFetcher parallelProviderFetcher;
    private final ItineraryValidator itineraryValidator;
    private final ItineraryDeduplicator itineraryDeduplicator;
    private final MarkupPolicy markupPolicy;
    private final ItineraryRepository itineraryRepository;
    private final IngestionEventPublisher ingestionEventPublisher;
    private final LatestIngestionReportStore latestIngestionReportStore;
    private final Clock clock;

    // In-memory lock is enough with a single instance; with several replicas use a distributed lock (pg_advisory_lock/ShedLock).
    private final ReentrantLock ingestionInProgressLock = new ReentrantLock();

    public RunIngestionUseCase(
            ParallelProviderFetcher parallelProviderFetcher,
            ItineraryValidator itineraryValidator,
            ItineraryDeduplicator itineraryDeduplicator,
            MarkupPolicy markupPolicy,
            ItineraryRepository itineraryRepository,
            IngestionEventPublisher ingestionEventPublisher,
            LatestIngestionReportStore latestIngestionReportStore,
            Clock clock) {
        this.parallelProviderFetcher = parallelProviderFetcher;
        this.itineraryValidator = itineraryValidator;
        this.itineraryDeduplicator = itineraryDeduplicator;
        this.markupPolicy = markupPolicy;
        this.itineraryRepository = itineraryRepository;
        this.ingestionEventPublisher = ingestionEventPublisher;
        this.latestIngestionReportStore = latestIngestionReportStore;
        this.clock = clock;
    }

    public IngestionReport runIngestion(IngestionTrigger trigger) {
        // tryLock, not lock: overlapping runs are rejected (HTTP 409), not queued.
        if (!ingestionInProgressLock.tryLock()) {
            throw new IngestionAlreadyRunningException();
        }
        try {
            return runIngestionWhileHoldingTheLock(trigger);
        } finally {
            ingestionInProgressLock.unlock();
        }
    }

    public boolean isIngestionInProgress() {
        return ingestionInProgressLock.isLocked();
    }

    private IngestionReport runIngestionWhileHoldingTheLock(IngestionTrigger trigger) {
        String ingestionId = UUID.randomUUID().toString();
        Instant startedAt = clock.instant();
        log.info("Ingestion {} started ({})", ingestionId, trigger);

        List<ProviderFetchOutcome> providerOutcomes = parallelProviderFetcher.fetchFromAllProviders();
        List<Itinerary> receivedItineraries = collectItinerariesFromAllProviders(providerOutcomes);

        ValidationOutcome validationOutcome = itineraryValidator.validate(receivedItineraries);
        List<Itinerary> uniqueItineraries = itineraryDeduplicator.keepCheapestPerDedupKey(validationOutcome.validItineraries());
        List<PricedItinerary> pricedItineraries = applyMarkup(uniqueItineraries);
        int itinerariesStored = itineraryRepository.saveKeepingCheapest(pricedItineraries);

        List<ProviderFetchResult> providerResults = collectProviderResults(providerOutcomes);
        IngestionReport report = new IngestionReport(
                ingestionId,
                trigger,
                startedAt,
                clock.instant(),
                IngestionOutcome.fromProviderResults(providerResults),
                providerResults,
                receivedItineraries.size(),
                validationOutcome.rejectionsByReason(),
                validationOutcome.rejectedCount(),
                uniqueItineraries.size(),
                itinerariesStored,
                markupPolicy.markupPercentage());

        latestIngestionReportStore.remember(report);
        ingestionEventPublisher.publish(report.toCompletedEvent());
        logSummary(report);
        return report;
    }

    private List<Itinerary> collectItinerariesFromAllProviders(List<ProviderFetchOutcome> providerOutcomes) {
        List<Itinerary> allItineraries = new ArrayList<>();
        for (ProviderFetchOutcome providerOutcome : providerOutcomes) {
            allItineraries.addAll(providerOutcome.itineraries());
        }
        return allItineraries;
    }

    private List<ProviderFetchResult> collectProviderResults(List<ProviderFetchOutcome> providerOutcomes) {
        List<ProviderFetchResult> providerResults = new ArrayList<>();
        for (ProviderFetchOutcome providerOutcome : providerOutcomes) {
            providerResults.add(providerOutcome.result());
        }
        return providerResults;
    }

    private List<PricedItinerary> applyMarkup(List<Itinerary> itineraries) {
        List<PricedItinerary> pricedItineraries = new ArrayList<>();
        for (Itinerary itinerary : itineraries) {
            pricedItineraries.add(markupPolicy.price(itinerary));
        }
        return pricedItineraries;
    }

    private void logSummary(IngestionReport report) {
        log.info("Ingestion {} finished: {} in {} ms. Received={}, discarded={}, unique={}, saved/cheapened={}",
                report.ingestionId(),
                report.outcome(),
                report.duration().toMillis(),
                report.itinerariesReceived(),
                report.itinerariesRejected(),
                report.uniqueItineraries(),
                report.itinerariesStored());
    }
}
