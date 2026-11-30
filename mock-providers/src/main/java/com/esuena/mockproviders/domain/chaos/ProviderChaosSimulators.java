package com.esuena.mockproviders.domain.chaos;

import com.esuena.mockproviders.domain.ProviderName;

import java.util.EnumMap;
import java.util.Map;

public final class ProviderChaosSimulators {

    private final Map<ProviderName, ChaosSimulator> simulatorByProvider;

    public ProviderChaosSimulators(Map<ProviderName, ChaosSimulator> simulatorByProvider) {
        this.simulatorByProvider = new EnumMap<>(ProviderName.class);
        for (ProviderName provider : ProviderName.values()) {
            ChaosSimulator simulator = simulatorByProvider.get(provider);
            if (simulator == null) {
                throw new IllegalArgumentException("Missing chaos simulator for provider " + provider);
            }
            this.simulatorByProvider.put(provider, simulator);
        }
    }

    public ChaosSimulator simulatorFor(ProviderName provider) {
        return simulatorByProvider.get(provider);
    }
}
