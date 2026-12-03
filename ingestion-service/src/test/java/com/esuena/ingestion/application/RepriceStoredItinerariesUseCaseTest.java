package com.esuena.ingestion.application;

import com.esuena.ingestion.domain.TestItineraries;
import com.esuena.ingestion.domain.TestProviderMarkups;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.domain.pricing.MarkupPolicy;
import com.esuena.ingestion.domain.pricing.ProviderMarkupPolicies;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RepriceStoredItinerariesUseCaseTest {

    private final ExecutorService virtualThreadExecutor = Executors.newVirtualThreadPerTaskExecutor();

    @AfterEach
    void stopExecutor() {
        virtualThreadExecutor.shutdownNow();
    }

    @Test
    void repricesOnlyTheProvidersWhoseMarkupChanged() {
        // given
        InMemoryItineraryRepository repository = repositoryWithStoredOffersAndAppliedMarkup("5", "5", "5");
        ProviderMarkupPolicies markupsNow = TestProviderMarkups.withPercentages("5", "8", "5");
        RepriceStoredItinerariesUseCase useCase = new RepriceStoredItinerariesUseCase(new IngestionLock(), repository, markupsNow);

        // when
        useCase.repriceProvidersWhoseMarkupChanged();

        // then
        assertThat(repository.repricedProviders()).containsExactly(ProviderName.BETA);
        assertThat(repository.appliedMarkupPercentage(ProviderName.BETA)).contains(new BigDecimal("8"));
        assertThat(repository.savedItineraries().get(1).finalPrice().amount()).isEqualTo(new BigDecimal("108.00"));
    }

    @Test
    void skipsRepricingWhenNoMarkupChanged() {
        // given
        InMemoryItineraryRepository repository = repositoryWithStoredOffersAndAppliedMarkup("5", "5", "5");
        ProviderMarkupPolicies unchangedMarkups = TestProviderMarkups.fivePercentForEveryProvider();
        RepriceStoredItinerariesUseCase useCase = new RepriceStoredItinerariesUseCase(new IngestionLock(), repository, unchangedMarkups);

        // when
        useCase.repriceProvidersWhoseMarkupChanged();

        // then
        assertThat(repository.repricedProviders()).isEmpty();
    }

    @Test
    void repricesWhenNoMarkupWasEverRecorded() {
        // given
        InMemoryItineraryRepository repository = repositoryWithStoredOffersAndAppliedMarkup(null, null, null);
        ProviderMarkupPolicies markups = TestProviderMarkups.fivePercentForEveryProvider();
        RepriceStoredItinerariesUseCase useCase = new RepriceStoredItinerariesUseCase(new IngestionLock(), repository, markups);

        // when
        useCase.repriceProvidersWhoseMarkupChanged();

        // then
        assertThat(repository.repricedProviders()).containsExactly(ProviderName.ALPHA, ProviderName.BETA, ProviderName.GAMMA);
        assertThat(repository.appliedMarkupPercentage(ProviderName.GAMMA)).contains(new BigDecimal("5"));
    }

    @Test
    void rejectsAnIngestionWhileRepricingIsRunning() throws Exception {
        // given
        IngestionUseCaseTestAssembly assembly = new IngestionUseCaseTestAssembly(List.of(
                FixedResponseProviderClient.returning(ProviderName.ALPHA, List.of())), virtualThreadExecutor);
        BlockingRepricingRepository blockingRepository = new BlockingRepricingRepository();
        RepriceStoredItinerariesUseCase useCase = new RepriceStoredItinerariesUseCase(
                assembly.ingestionLock, blockingRepository, TestProviderMarkups.fivePercentForEveryProvider());
        Future<?> repricing = virtualThreadExecutor.submit(useCase::repriceProvidersWhoseMarkupChanged);
        blockingRepository.waitUntilRepricingStarts();

        // when / then
        assertThatThrownBy(() -> assembly.useCase.runIngestion(IngestionTrigger.MANUAL))
                .isInstanceOf(IngestionAlreadyRunningException.class);

        blockingRepository.letRepricingFinish();
        repricing.get();
        assertThat(assembly.useCase.isIngestionInProgress()).isFalse();
    }

    private InMemoryItineraryRepository repositoryWithStoredOffersAndAppliedMarkup(
            String alphaApplied, String betaApplied, String gammaApplied) {
        InMemoryItineraryRepository repository = new InMemoryItineraryRepository();
        ProviderMarkupPolicies markupsWhenStored = TestProviderMarkups.fivePercentForEveryProvider();
        repository.saveKeepingCheapest(List.of(
                markupsWhenStored.price(TestItineraries.directMadridToParis(ProviderName.ALPHA, "100.00")),
                markupsWhenStored.price(TestItineraries.itinerary(ProviderName.BETA, "IB", "100.00",
                        List.of(TestItineraries.segment("IB3456", "MAD", "BCN",
                                TestItineraries.MADRID_DEPARTURE, TestItineraries.PARIS_ARRIVAL))))));
        rememberIfRecorded(repository, ProviderName.ALPHA, alphaApplied);
        rememberIfRecorded(repository, ProviderName.BETA, betaApplied);
        rememberIfRecorded(repository, ProviderName.GAMMA, gammaApplied);
        return repository;
    }

    private static void rememberIfRecorded(InMemoryItineraryRepository repository, ProviderName provider, String percentage) {
        if (percentage != null) {
            repository.rememberAppliedMarkup(provider, new BigDecimal(percentage));
        }
    }

    private static final class BlockingRepricingRepository extends InMemoryItineraryRepository {

        private final CountDownLatch repricingStarted = new CountDownLatch(1);
        private final CountDownLatch repricingMayFinish = new CountDownLatch(1);

        @Override
        public int repriceFinalPrices(ProviderName provider, MarkupPolicy markupPolicy) {
            repricingStarted.countDown();
            waitUntilTheTestLetsRepricingFinish();
            return super.repriceFinalPrices(provider, markupPolicy);
        }

        void waitUntilRepricingStarts() throws InterruptedException {
            repricingStarted.await();
        }

        void letRepricingFinish() {
            repricingMayFinish.countDown();
        }

        private void waitUntilTheTestLetsRepricingFinish() {
            try {
                repricingMayFinish.await();
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while the test held the repricing", interrupted);
            }
        }
    }
}
