package com.esuena.ingestion.infrastructure.config;

import com.esuena.ingestion.infrastructure.resilience.ProviderResilienceSettings;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Duration;

@ConfigurationProperties(prefix = "ingestion")
public record IngestionProperties(
        ProviderMarkups markup,
        Duration providerWaitDeadline,
        ConnectionRules connectionRules,
        ProviderUrls providers,
        ProviderResilienceSettings resilience,
        Persistence persistence,
        Schedule schedule) {

    public record ConnectionRules(Duration minimumConnection, Duration maximumConnection) {
    }

    public record ProviderMarkups(BigDecimal alphaPercentage, BigDecimal betaPercentage, BigDecimal gammaPercentage) {
    }

    public record ProviderUrls(URI alphaUrl, URI betaUrl, URI gammaUrl) {
    }

    public record Persistence(int batchSize) {
    }

    public record Schedule(boolean enabled, Duration initialDelay, Duration interval) {
    }
}
