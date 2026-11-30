package com.esuena.search.application;

import com.esuena.search.domain.status.IngestionOutcome;
import com.esuena.search.domain.status.ProviderFetchStatus;
import com.esuena.search.domain.status.ProviderStatus;
import com.esuena.search.domain.status.ProviderStatusSnapshot;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class IngestionNotificationServiceTest {

    private final InMemorySearchCache searchCache = new InMemorySearchCache();
    private final RecordingIngestionListener listener = new RecordingIngestionListener();

    @Test
    void invalidatesTheCacheRemembersTheStatusAndNotifiesListenersWhenAnIngestionCompletes() {
        // given
        IngestionNotificationService service = new IngestionNotificationService(searchCache, List.of(listener));
        ProviderStatusSnapshot ingestion = partialIngestionWithBetaTimingOut("ingestion-1");

        // when
        service.onIngestionCompleted(ingestion);

        // then
        assertThat(searchCache.invalidations()).isEqualTo(1);
        assertThat(service.latestKnownIngestion()).contains(ingestion);
        assertThat(listener.receivedIngestions()).containsExactly(ingestion);
    }

    @Test
    void remembersAPastIngestionWithoutInvalidatingOrNotifying() {
        // given
        IngestionNotificationService service = new IngestionNotificationService(searchCache, List.of(listener));
        ProviderStatusSnapshot pastIngestion = partialIngestionWithBetaTimingOut("ingestion-0");

        // when
        service.rememberIngestionThatAlreadyHappened(pastIngestion);

        // then
        assertThat(service.latestKnownIngestion()).contains(pastIngestion);
        assertThat(searchCache.invalidations()).isZero();
        assertThat(listener.receivedIngestions()).isEmpty();
    }

    @Test
    void keepsNotifyingTheOtherListenersWhenOneOfThemFails() {
        // given
        IngestionNotificationService service =
                new IngestionNotificationService(searchCache, List.of(new AlwaysFailingListener(), listener));
        ProviderStatusSnapshot ingestion = partialIngestionWithBetaTimingOut("ingestion-2");

        // when
        service.onIngestionCompleted(ingestion);

        // then
        assertThat(listener.receivedIngestions()).containsExactly(ingestion);
    }

    @Test
    void knowsNothingBeforeTheFirstIngestion() {
        // given
        IngestionNotificationService service = new IngestionNotificationService(searchCache, List.of(listener));

        // when / then
        assertThat(service.latestKnownIngestion()).isEmpty();
    }

    private static ProviderStatusSnapshot partialIngestionWithBetaTimingOut(String ingestionId) {
        return new ProviderStatusSnapshot(ingestionId,
                Instant.parse("2026-11-27T10:00:00Z"), Instant.parse("2026-11-27T10:00:03Z"),
                IngestionOutcome.PARTIAL, 4000, 320, 3100, 3100,
                List.of(new ProviderStatus("ALPHA", ProviderFetchStatus.OK, 2000, 1830, null),
                        new ProviderStatus("BETA", ProviderFetchStatus.TIMEOUT, 0, 3002, "No answer in 3000 ms")));
    }

    private static final class AlwaysFailingListener implements IngestionCompletedListener {

        @Override
        public void onIngestionCompleted(ProviderStatusSnapshot latestIngestion) {
            throw new IllegalStateException("navegador roto");
        }
    }
}
