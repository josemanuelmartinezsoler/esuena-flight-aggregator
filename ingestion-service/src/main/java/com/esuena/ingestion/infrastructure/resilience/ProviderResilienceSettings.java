package com.esuena.ingestion.infrastructure.resilience;

import java.time.Duration;

public record ProviderResilienceSettings(
        Duration timeLimit,
        RetrySettings retry,
        CircuitBreakerSettings circuitBreaker) {

    public record RetrySettings(
            int maxAttempts,
            Duration initialBackoff,
            double backoffMultiplier,
            double jitterFactor) {
    }

    public record CircuitBreakerSettings(
            int slidingWindowSize,
            int minimumNumberOfCalls,
            float failureRateThreshold,
            Duration waitDurationInOpenState,
            int permittedCallsInHalfOpenState) {
    }
}
