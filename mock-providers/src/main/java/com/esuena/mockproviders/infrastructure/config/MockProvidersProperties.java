package com.esuena.mockproviders.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "mock")
public record MockProvidersProperties(
        int itinerariesPerProvider,
        long catalogSeed,
        ProviderChaosProperties alpha,
        ProviderChaosProperties beta,
        ProviderChaosProperties gamma) {
}
