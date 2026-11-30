package com.esuena.search.application;

import com.esuena.search.domain.port.SearchCache;
import com.esuena.search.domain.status.ProviderStatusSnapshot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

public final class IngestionNotificationService {

    private static final Logger log = LoggerFactory.getLogger(IngestionNotificationService.class);

    private final SearchCache searchCache;
    private final List<IngestionCompletedListener> listeners;
    private final AtomicReference<ProviderStatusSnapshot> latestKnownIngestion = new AtomicReference<>();

    public IngestionNotificationService(SearchCache searchCache, List<IngestionCompletedListener> listeners) {
        this.searchCache = searchCache;
        this.listeners = List.copyOf(listeners);
    }

    public void onIngestionCompleted(ProviderStatusSnapshot completedIngestion) {
        searchCache.invalidateAll();
        latestKnownIngestion.set(completedIngestion);
        log.info("Ingestion {} received ({}): cache invalidated, notifying {} listeners",
                completedIngestion.ingestionId(), completedIngestion.outcome(), listeners.size());
        notifyEveryListener(completedIngestion);
    }

    public void rememberIngestionThatAlreadyHappened(ProviderStatusSnapshot pastIngestion) {
        latestKnownIngestion.set(pastIngestion);
    }

    public Optional<ProviderStatusSnapshot> latestKnownIngestion() {
        return Optional.ofNullable(latestKnownIngestion.get());
    }

    private void notifyEveryListener(ProviderStatusSnapshot completedIngestion) {
        for (IngestionCompletedListener listener : listeners) {
            try {
                listener.onIngestionCompleted(completedIngestion);
            } catch (RuntimeException listenerFailure) {
                log.warn("An ingestion listener failed and was skipped: {}", listenerFailure.getMessage());
            }
        }
    }
}
