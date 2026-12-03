package com.esuena.ingestion.application;

import com.esuena.ingestion.domain.dedup.ItineraryDeduplicator;
import com.esuena.ingestion.domain.ingestion.IngestionOutcome;
import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.PricedItinerary;
import com.esuena.ingestion.domain.port.IngestionEventPublisher;
import com.esuena.ingestion.domain.port.ItineraryRepository;
import com.esuena.ingestion.domain.pricing.ProviderMarkupPolicies;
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

// Ingestion pipeline: fetch (parallel) -> validate -> markup (per provider) -> dedup -> upsert -> publish event.
// Validate BEFORE markup and dedup: otherwise a broken-but-cheap offer could win and hide the good one.
// Markup BEFORE dedup: the customer must see the cheapest sellable price, and each provider has its own markup.
// Plain Java (no Spring) so it can be unit-tested with fake providers and repositories.
public final class RunIngestionUseCase {

    private static final Logger log = LoggerFactory.getLogger(RunIngestionUseCase.class);

    private final ParallelProviderFetcher parallelProviderFetcher;
    private final ItineraryValidator itineraryValidator;
    private final ItineraryDeduplicator itineraryDeduplicator;
    private final ProviderMarkupPolicies providerMarkupPolicies;
    private final ItineraryRepository itineraryRepository;
    private final IngestionEventPublisher ingestionEventPublisher;
    private final LatestIngestionReportStore latestIngestionReportStore;
    private final IngestionLock ingestionLock;
    private final Clock clock;

    public RunIngestionUseCase(
            ParallelProviderFetcher parallelProviderFetcher,
            ItineraryValidator itineraryValidator,
            ItineraryDeduplicator itineraryDeduplicator,
            ProviderMarkupPolicies providerMarkupPolicies,
            ItineraryRepository itineraryRepository,
            IngestionEventPublisher ingestionEventPublisher,
            LatestIngestionReportStore latestIngestionReportStore,
            IngestionLock ingestionLock,
            Clock clock) {
        this.parallelProviderFetcher = parallelProviderFetcher;
        this.itineraryValidator = itineraryValidator;
        this.itineraryDeduplicator = itineraryDeduplicator;
        this.providerMarkupPolicies = providerMarkupPolicies;
        this.itineraryRepository = itineraryRepository;
        this.ingestionEventPublisher = ingestionEventPublisher;
        this.latestIngestionReportStore = latestIngestionReportStore;
        this.ingestionLock = ingestionLock;
        this.clock = clock;
    }

    public IngestionReport runIngestion(IngestionTrigger trigger) {
        // tryAcquire, not acquire: overlapping runs are rejected (HTTP 409), not queued.
        if (!ingestionLock.tryAcquire()) {
            throw new IngestionAlreadyRunningException();
        }
        try {
            return runIngestionWhileHoldingTheLock(trigger);
        } finally {
            ingestionLock.release();
        }
    }

    public boolean isIngestionInProgress() {
        return ingestionLock.isHeld();
    }

    private IngestionReport runIngestionWhileHoldingTheLock(IngestionTrigger trigger) {
        String ingestionId = UUID.randomUUID().toString();
        Instant startedAt = clock.instant();
        log.info("Ingestion {} started ({})", ingestionId, trigger);

        List<ProviderFetchOutcome> providerOutcomes = parallelProviderFetcher.fetchFromAllProviders();
        List<Itinerary> receivedItineraries = collectItinerariesFromAllProviders(providerOutcomes);

        ValidationOutcome validationOutcome = itineraryValidator.validate(receivedItineraries);
        List<PricedItinerary> pricedItineraries = applyMarkupPerProvider(validationOutcome.validItineraries());
        List<PricedItinerary> uniqueItineraries = itineraryDeduplicator.keepCheapestPerDedupKey(pricedItineraries);
        int itinerariesStored = itineraryRepository.saveKeepingCheapest(uniqueItineraries);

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
                providerMarkupPolicies.markupPercentageByProvider());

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

    private List<PricedItinerary> applyMarkupPerProvider(List<Itinerary> itineraries) {
        List<PricedItinerary> pricedItineraries = new ArrayList<>();
        for (Itinerary itinerary : itineraries) {
            pricedItineraries.add(providerMarkupPolicies.price(itinerary));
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
