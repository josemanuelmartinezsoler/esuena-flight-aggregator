package com.esuena.mockproviders.application;

import com.esuena.mockproviders.application.port.LatencyWaiter;
import com.esuena.mockproviders.domain.ProviderName;
import com.esuena.mockproviders.domain.catalog.ProviderCatalogs;
import com.esuena.mockproviders.domain.catalog.ProviderItinerary;
import com.esuena.mockproviders.domain.chaos.ChaosDecision;
import com.esuena.mockproviders.domain.chaos.ProviderChaosSimulators;

import java.util.List;

public class ProviderResponseSimulator {

    private final ProviderCatalogs providerCatalogs;
    private final ProviderChaosSimulators providerChaosSimulators;
    private final LatencyWaiter latencyWaiter;

    public ProviderResponseSimulator(
            ProviderCatalogs providerCatalogs,
            ProviderChaosSimulators providerChaosSimulators,
            LatencyWaiter latencyWaiter) {
        this.providerCatalogs = providerCatalogs;
        this.providerChaosSimulators = providerChaosSimulators;
        this.latencyWaiter = latencyWaiter;
    }

    public List<ProviderItinerary> respondToFlightSearch(ProviderName provider) {
        ChaosDecision decision = providerChaosSimulators.simulatorFor(provider).decideNextCall();

        latencyWaiter.waitFor(decision.latency());

        if (decision.shouldFail()) {
            throw new SimulatedProviderFailureException(provider);
        }
        return providerCatalogs.catalogOf(provider);
    }
}
