package com.esuena.ingestion.application;

import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.domain.port.FlightProviderClient;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public final class BlockingProviderClient implements FlightProviderClient {

    private final ProviderName provider;
    private final CountDownLatch callStarted = new CountDownLatch(1);
    private final CountDownLatch allowedToAnswer = new CountDownLatch(1);

    public BlockingProviderClient(ProviderName provider) {
        this.provider = provider;
    }

    @Override
    public ProviderName providerName() {
        return provider;
    }

    @Override
    public List<Itinerary> fetchItineraries() {
        callStarted.countDown();
        try {
            allowedToAnswer.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
        return List.of();
    }

    public void waitUntilCalled() throws InterruptedException {
        callStarted.await(10, TimeUnit.SECONDS);
    }

    public void answerNow() {
        allowedToAnswer.countDown();
    }
}
