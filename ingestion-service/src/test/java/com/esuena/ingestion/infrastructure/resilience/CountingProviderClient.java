package com.esuena.ingestion.infrastructure.resilience;

import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.domain.port.FlightProviderClient;
import com.esuena.ingestion.infrastructure.provider.ProviderHttpStatusException;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

final class CountingProviderClient implements FlightProviderClient {

    private final ProviderName provider;
    private final int httpStatusToFailWith;
    private final Duration delayBeforeAnswering;
    private final AtomicInteger callCount = new AtomicInteger();

    private CountingProviderClient(ProviderName provider, int httpStatusToFailWith, Duration delayBeforeAnswering) {
        this.provider = provider;
        this.httpStatusToFailWith = httpStatusToFailWith;
        this.delayBeforeAnswering = delayBeforeAnswering;
    }

    static CountingProviderClient alwaysFailingWithHttpStatus(int httpStatus) {
        return new CountingProviderClient(ProviderName.BETA, httpStatus, Duration.ZERO);
    }

    static CountingProviderClient answeringAfter(Duration delay) {
        return new CountingProviderClient(ProviderName.ALPHA, 0, delay);
    }

    @Override
    public ProviderName providerName() {
        return provider;
    }

    @Override
    public List<Itinerary> fetchItineraries() {
        callCount.incrementAndGet();
        if (httpStatusToFailWith != 0) {
            throw new ProviderHttpStatusException(provider, httpStatusToFailWith);
        }
        sleepQuietly(delayBeforeAnswering);
        return List.of();
    }

    int callCount() {
        return callCount.get();
    }

    private static void sleepQuietly(Duration delay) {
        try {
            Thread.sleep(delay);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }
}
