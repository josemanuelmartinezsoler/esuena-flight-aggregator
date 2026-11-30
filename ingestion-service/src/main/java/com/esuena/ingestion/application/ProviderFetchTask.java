package com.esuena.ingestion.application;

import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.domain.port.FlightProviderClient;
import com.esuena.ingestion.domain.provider.ProviderFetchException;
import com.esuena.ingestion.domain.provider.ProviderFetchStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.Callable;

final class ProviderFetchTask implements Callable<ProviderFetchOutcome> {

    private static final Logger log = LoggerFactory.getLogger(ProviderFetchTask.class);

    private final FlightProviderClient flightProviderClient;

    ProviderFetchTask(FlightProviderClient flightProviderClient) {
        this.flightProviderClient = flightProviderClient;
    }

    @Override
    public ProviderFetchOutcome call() {
        ProviderName provider = flightProviderClient.providerName();
        long startNanos = System.nanoTime();
        try {
            List<Itinerary> itineraries = flightProviderClient.fetchItineraries();
            Duration duration = elapsedSince(startNanos);
            log.info("Provider {} OK: {} itineraries in {} ms", provider, itineraries.size(), duration.toMillis());
            return ProviderFetchOutcome.succeeded(provider, itineraries, duration);
        } catch (ProviderFetchException providerFailure) {
            Duration duration = elapsedSince(startNanos);
            log.warn("Provider {} {} after {} ms: {}",
                    provider, providerFailure.status(), duration.toMillis(), providerFailure.getMessage());
            return ProviderFetchOutcome.failed(provider, providerFailure.status(), duration, providerFailure.getMessage());
        } catch (RuntimeException unexpectedFailure) {
            Duration duration = elapsedSince(startNanos);
            log.error("Unexpected failure calling provider {}", provider, unexpectedFailure);
            return ProviderFetchOutcome.failed(
                    provider, ProviderFetchStatus.FAILED, duration, "Unexpected error: " + unexpectedFailure.getMessage());
        }
    }

    private static Duration elapsedSince(long startNanos) {
        return Duration.ofNanos(System.nanoTime() - startNanos);
    }
}
