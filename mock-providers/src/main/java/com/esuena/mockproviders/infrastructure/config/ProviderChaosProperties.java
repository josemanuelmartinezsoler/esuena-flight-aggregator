package com.esuena.mockproviders.infrastructure.config;

import com.esuena.mockproviders.domain.chaos.ChaosSettings;

public record ProviderChaosProperties(long minLatencyMs, long maxLatencyMs, double errorRate) {

    public ChaosSettings toChaosSettings() {
        return new ChaosSettings(minLatencyMs, maxLatencyMs, errorRate);
    }
}
