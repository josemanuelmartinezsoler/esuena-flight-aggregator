package com.esuena.ingestion.infrastructure.resilience;

import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.domain.port.FlightProviderClient;
import com.esuena.ingestion.domain.provider.ProviderFetchException;
import com.esuena.ingestion.domain.provider.ProviderFetchStatus;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.timelimiter.TimeLimiter;

import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeoutException;

// Decorator. Layers, outside to inside: Retry -> CircuitBreaker -> TimeLimiter -> HTTP call.
// Retry is outermost so each attempt re-passes the breaker and gets its own time limit.
public final class ResilientFlightProviderClient implements FlightProviderClient {

    private final FlightProviderClient httpClientWithoutProtection;
    private final Retry retry;
    private final CircuitBreaker circuitBreaker;
    private final TimeLimiter timeLimiter;
    private final ExecutorService timeLimitedCallExecutor;

    public ResilientFlightProviderClient(
            FlightProviderClient httpClientWithoutProtection,
            Retry retry,
            CircuitBreaker circuitBreaker,
            TimeLimiter timeLimiter,
            ExecutorService timeLimitedCallExecutor) {
        this.httpClientWithoutProtection = httpClientWithoutProtection;
        this.retry = retry;
        this.circuitBreaker = circuitBreaker;
        this.timeLimiter = timeLimiter;
        this.timeLimitedCallExecutor = timeLimitedCallExecutor;
    }

    @Override
    public ProviderName providerName() {
        return httpClientWithoutProtection.providerName();
    }

    public CircuitBreaker.State circuitBreakerState() {
        return circuitBreaker.getState();
    }

    @Override
    public List<Itinerary> fetchItineraries() {
        try {
            return retry.executeCallable(this::fetchThroughCircuitBreaker);
        } catch (Exception failure) {
            throw translateToProviderFetchException(failure);
        }
    }

    private List<Itinerary> fetchThroughCircuitBreaker() throws Exception {
        return circuitBreaker.executeCallable(this::fetchWithinTimeLimit);
    }

    private List<Itinerary> fetchWithinTimeLimit() throws Exception {
        return timeLimiter.executeFutureSupplier(this::startFetchInVirtualThread);
    }

    private Future<List<Itinerary>> startFetchInVirtualThread() {
        return timeLimitedCallExecutor.submit(this::fetchWithoutProtection);
    }

    private List<Itinerary> fetchWithoutProtection() {
        return httpClientWithoutProtection.fetchItineraries();
    }

    private ProviderFetchException translateToProviderFetchException(Exception failure) {
        Throwable rootFailure = unwrapExecutionException(failure);
        ProviderName provider = providerName();

        if (rootFailure instanceof ProviderFetchException providerFetchException) {
            return providerFetchException;
        }
        if (rootFailure instanceof TimeoutException) {
            return new ProviderFetchException(provider, ProviderFetchStatus.TIMEOUT,
                    "No answer in " + timeLimiter.getTimeLimiterConfig().getTimeoutDuration().toMillis() + " ms",
                    rootFailure);
        }
        if (rootFailure instanceof CallNotPermittedException) {
            return new ProviderFetchException(provider, ProviderFetchStatus.CIRCUIT_OPEN,
                    "Circuit breaker open: the provider is not called for a while", rootFailure);
        }
        if (rootFailure instanceof InterruptedException) {
            Thread.currentThread().interrupt();
            return new ProviderFetchException(provider, ProviderFetchStatus.FAILED, "Llamada interrumpida", rootFailure);
        }
        return new ProviderFetchException(provider, ProviderFetchStatus.FAILED,
                "Unexpected error: " + rootFailure.getMessage(), rootFailure);
    }

    private static Throwable unwrapExecutionException(Exception failure) {
        if (failure instanceof ExecutionException && failure.getCause() != null) {
            return failure.getCause();
        }
        return failure;
    }
}
