package com.esuena.ingestion.application;

import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.domain.port.FlightProviderClient;
import com.esuena.ingestion.domain.provider.ProviderFetchStatus;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

// Calls all providers at once: total time = slowest provider, not the sum.
// Virtual threads: the work is pure I/O waiting, so threads are cheap and the code stays blocking-style.
// Global deadline as a safety net in case a per-provider timeout is not honoured.
public final class ParallelProviderFetcher {

    private final List<FlightProviderClient> flightProviderClients;
    private final ExecutorService virtualThreadExecutor;
    private final Duration overallDeadline;

    public ParallelProviderFetcher(
            List<FlightProviderClient> flightProviderClients, ExecutorService virtualThreadExecutor, Duration overallDeadline) {
        this.flightProviderClients = List.copyOf(flightProviderClients);
        this.virtualThreadExecutor = Objects.requireNonNull(virtualThreadExecutor, "The executor is required");
        this.overallDeadline = Objects.requireNonNull(overallDeadline, "The global deadline is required");
    }

    public List<ProviderFetchOutcome> fetchFromAllProviders() {
        long startNanos = System.nanoTime();
        long deadlineNanos = startNanos + overallDeadline.toNanos();

        List<SubmittedFetch> submittedFetches = new ArrayList<>();
        for (FlightProviderClient flightProviderClient : flightProviderClients) {
            Future<ProviderFetchOutcome> pendingOutcome = virtualThreadExecutor.submit(new ProviderFetchTask(flightProviderClient));
            submittedFetches.add(new SubmittedFetch(flightProviderClient.providerName(), pendingOutcome));
        }

        List<ProviderFetchOutcome> outcomes = new ArrayList<>();
        for (SubmittedFetch submittedFetch : submittedFetches) {
            outcomes.add(waitForOutcome(submittedFetch, startNanos, deadlineNanos));
        }
        return outcomes;
    }

    private ProviderFetchOutcome waitForOutcome(SubmittedFetch submittedFetch, long startNanos, long deadlineNanos) {
        long remainingNanos = Math.max(0, deadlineNanos - System.nanoTime());
        try {
            return submittedFetch.pendingOutcome().get(remainingNanos, TimeUnit.NANOSECONDS);
        } catch (TimeoutException deadlineExceeded) {
            submittedFetch.pendingOutcome().cancel(true);
            return ProviderFetchOutcome.failed(submittedFetch.provider(), ProviderFetchStatus.TIMEOUT,
                    elapsedSince(startNanos), "Global ingestion deadline exceeded (" + overallDeadline + ")");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            submittedFetch.pendingOutcome().cancel(true);
            return ProviderFetchOutcome.failed(submittedFetch.provider(), ProviderFetchStatus.FAILED,
                    elapsedSince(startNanos), "Ingestion interrupted");
        } catch (ExecutionException unexpectedFailure) {
            return ProviderFetchOutcome.failed(submittedFetch.provider(), ProviderFetchStatus.FAILED,
                    elapsedSince(startNanos), "Unexpected error: " + unexpectedFailure.getCause());
        }
    }

    private static Duration elapsedSince(long startNanos) {
        return Duration.ofNanos(System.nanoTime() - startNanos);
    }

    private record SubmittedFetch(ProviderName provider, Future<ProviderFetchOutcome> pendingOutcome) {
    }
}
