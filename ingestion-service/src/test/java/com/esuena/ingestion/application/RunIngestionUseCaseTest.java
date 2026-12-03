package com.esuena.ingestion.application;

import com.esuena.ingestion.domain.TestItineraries;
import com.esuena.ingestion.domain.TestProviderMarkups;
import com.esuena.ingestion.domain.ingestion.IngestionCompleted;
import com.esuena.ingestion.domain.ingestion.IngestionOutcome;
import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.PricedItinerary;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.domain.port.FlightProviderClient;
import com.esuena.ingestion.domain.provider.ProviderFetchException;
import com.esuena.ingestion.domain.provider.ProviderFetchStatus;
import com.esuena.ingestion.domain.validation.RejectionReason;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RunIngestionUseCaseTest {

    private final ExecutorService virtualThreadExecutor = Executors.newVirtualThreadPerTaskExecutor();

    @AfterEach
    void stopExecutor() {
        virtualThreadExecutor.shutdownNow();
    }

    @Test
    void validatesDeduplicatesAppliesMarkupAndPublishesTheEvent() {
        // given
        Itinerary alphaOffer = TestItineraries.madridToAmsterdamViaParis(ProviderName.ALPHA, "150.00");
        Itinerary gammaOffer = TestItineraries.madridToAmsterdamViaParis(ProviderName.GAMMA, "100.00");
        Itinerary emptyBetaItinerary = TestItineraries.itinerary(ProviderName.BETA, "IB", "10.00", List.of());
        IngestionUseCaseTestAssembly assembly = new IngestionUseCaseTestAssembly(List.of(
                FixedResponseProviderClient.returning(ProviderName.ALPHA, List.of(alphaOffer)),
                FixedResponseProviderClient.returning(ProviderName.BETA, List.of(emptyBetaItinerary)),
                FixedResponseProviderClient.returning(ProviderName.GAMMA, List.of(gammaOffer))), virtualThreadExecutor);

        // when
        IngestionReport report = assembly.useCase.runIngestion(IngestionTrigger.MANUAL);

        // then
        assertThat(report.outcome()).isEqualTo(IngestionOutcome.COMPLETE);
        assertThat(report.itinerariesReceived()).isEqualTo(3);
        assertThat(report.rejectionsByReason()).containsEntry(RejectionReason.NO_SEGMENTS, 1);
        assertThat(report.uniqueItineraries()).isEqualTo(1);

        List<PricedItinerary> saved = assembly.repository.savedItineraries();
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).itinerary()).isEqualTo(gammaOffer);
        assertThat(saved.get(0).finalPrice().amount()).isEqualTo(new BigDecimal("105.00"));

        assertThat(assembly.eventPublisher.publishedEvents()).hasSize(1);
        assertThat(assembly.latestReportStore.latest()).contains(report);
    }

    @Test
    void reportCarriesTheMarkupOfEachProvider() {
        // given
        Itinerary alphaOffer = TestItineraries.directMadridToParis(ProviderName.ALPHA, "90.00");
        IngestionUseCaseTestAssembly assembly = new IngestionUseCaseTestAssembly(List.of(
                FixedResponseProviderClient.returning(ProviderName.ALPHA, List.of(alphaOffer)),
                FixedResponseProviderClient.returning(ProviderName.BETA, List.of()),
                FixedResponseProviderClient.returning(ProviderName.GAMMA, List.of())),
                virtualThreadExecutor,
                TestProviderMarkups.withPercentages("10", "7", "0"));

        // when
        IngestionReport report = assembly.useCase.runIngestion(IngestionTrigger.MANUAL);

        // then
        assertThat(report.markupPercentageByProvider()).containsEntry(ProviderName.ALPHA, new BigDecimal("10"));
        assertThat(report.markupPercentageByProvider()).containsEntry(ProviderName.BETA, new BigDecimal("7"));
        assertThat(report.markupPercentageByProvider()).containsEntry(ProviderName.GAMMA, new BigDecimal("0"));
    }

    @Test
    void finishesWithPartialResultsWhenOneProviderFails() {
        // given
        Itinerary alphaOffer = TestItineraries.directMadridToParis(ProviderName.ALPHA, "90.00");
        ProviderFetchException betaIsDown = new ProviderFetchException(ProviderName.BETA, ProviderFetchStatus.FAILED, "HTTP 500");
        IngestionUseCaseTestAssembly assembly = new IngestionUseCaseTestAssembly(List.of(
                FixedResponseProviderClient.returning(ProviderName.ALPHA, List.of(alphaOffer)),
                FixedResponseProviderClient.failingWith(betaIsDown)), virtualThreadExecutor);

        // when
        IngestionReport report = assembly.useCase.runIngestion(IngestionTrigger.SCHEDULED);

        // then
        assertThat(report.outcome()).isEqualTo(IngestionOutcome.PARTIAL);
        assertThat(report.providerResults().get(0).status()).isEqualTo(ProviderFetchStatus.OK);
        assertThat(report.providerResults().get(1).status()).isEqualTo(ProviderFetchStatus.FAILED);
        assertThat(report.providerResults().get(1).failureDetail()).isEqualTo("HTTP 500");
        assertThat(assembly.repository.savedItineraries()).hasSize(1);

        IngestionCompleted event = assembly.eventPublisher.publishedEvents().get(0);
        assertThat(event.outcome()).isEqualTo(IngestionOutcome.PARTIAL);
        assertThat(event.providerResults()).hasSize(2);
    }

    @Test
    void rejectsASecondIngestionWhileTheFirstIsStillRunning() throws Exception {
        // given
        BlockingProviderClient slowAlpha = new BlockingProviderClient(ProviderName.ALPHA);
        List<FlightProviderClient> providerClients = List.of(slowAlpha);
        IngestionUseCaseTestAssembly assembly = new IngestionUseCaseTestAssembly(providerClients, virtualThreadExecutor);
        Future<IngestionReport> firstIngestion = virtualThreadExecutor.submit(new ManualIngestion(assembly.useCase));
        slowAlpha.waitUntilCalled();

        // when / then
        assertThatThrownBy(() -> assembly.useCase.runIngestion(IngestionTrigger.MANUAL))
                .isInstanceOf(IngestionAlreadyRunningException.class);

        slowAlpha.answerNow();
        assertThat(firstIngestion.get().outcome()).isEqualTo(IngestionOutcome.COMPLETE);
        assertThat(assembly.useCase.isIngestionInProgress()).isFalse();
    }

    private static final class ManualIngestion implements Callable<IngestionReport> {

        private final RunIngestionUseCase useCase;

        private ManualIngestion(RunIngestionUseCase useCase) {
            this.useCase = useCase;
        }

        @Override
        public IngestionReport call() {
            return useCase.runIngestion(IngestionTrigger.MANUAL);
        }
    }
}
