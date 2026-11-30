package com.esuena.ingestion.infrastructure.resilience;

import com.esuena.ingestion.domain.port.FlightProviderClient;
import com.esuena.ingestion.domain.provider.ProviderFetchException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.timelimiter.TimeLimiter;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeoutException;

// One set of Resilience4j instances PER provider, so a failing Beta never opens Alpha's circuit.
public final class ResilientFlightProviderClientFactory {

    private final ProviderResilienceSettings settings;
    private final ExecutorService timeLimitedCallExecutor;

    public ResilientFlightProviderClientFactory(ProviderResilienceSettings settings, ExecutorService timeLimitedCallExecutor) {
        this.settings = settings;
        this.timeLimitedCallExecutor = timeLimitedCallExecutor;
    }

    public ResilientFlightProviderClient protect(FlightProviderClient httpClientWithoutProtection) {
        String instanceName = httpClientWithoutProtection.providerName().name();
        return new ResilientFlightProviderClient(
                httpClientWithoutProtection,
                Retry.of(instanceName, buildRetryConfig()),
                CircuitBreaker.of(instanceName, buildCircuitBreakerConfig()),
                TimeLimiter.of(instanceName, buildTimeLimiterConfig()),
                timeLimitedCallExecutor);
    }

    private RetryConfig buildRetryConfig() {
        ProviderResilienceSettings.RetrySettings retrySettings = settings.retry();
        IntervalFunction exponentialBackoffWithJitter = IntervalFunction.ofExponentialRandomBackoff(
                retrySettings.initialBackoff(), retrySettings.backoffMultiplier(), retrySettings.jitterFactor());
        return RetryConfig.custom()
                .maxAttempts(retrySettings.maxAttempts())
                .intervalFunction(exponentialBackoffWithJitter)
                .retryOnException(new RetryOnlyOnHttp500())
                .build();
    }

    private CircuitBreakerConfig buildCircuitBreakerConfig() {
        ProviderResilienceSettings.CircuitBreakerSettings breakerSettings = settings.circuitBreaker();
        return CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(breakerSettings.slidingWindowSize())
                .minimumNumberOfCalls(breakerSettings.minimumNumberOfCalls())
                .failureRateThreshold(breakerSettings.failureRateThreshold())
                .waitDurationInOpenState(breakerSettings.waitDurationInOpenState())
                .permittedNumberOfCallsInHalfOpenState(breakerSettings.permittedCallsInHalfOpenState())
                .automaticTransitionFromOpenToHalfOpenEnabled(true)
                .recordExceptions(ProviderFetchException.class, TimeoutException.class, IOException.class)
                .build();
    }

    private TimeLimiterConfig buildTimeLimiterConfig() {
        return TimeLimiterConfig.custom()
                .timeoutDuration(settings.timeLimit())
                .cancelRunningFuture(true)
                .build();
    }
}
