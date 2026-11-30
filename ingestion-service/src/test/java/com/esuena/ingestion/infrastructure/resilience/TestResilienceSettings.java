package com.esuena.ingestion.infrastructure.resilience;

import java.time.Duration;

public final class TestResilienceSettings {

    private TestResilienceSettings() {
    }

    public static ProviderResilienceSettings withTimeLimit(Duration timeLimit) {
        return new ProviderResilienceSettings(
                timeLimit,
                new ProviderResilienceSettings.RetrySettings(3, Duration.ofMillis(20), 2.0, 0.5),
                new ProviderResilienceSettings.CircuitBreakerSettings(10, 5, 50f, Duration.ofSeconds(30), 2));
    }
}
