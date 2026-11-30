package com.esuena.mockproviders.application;

import com.esuena.mockproviders.domain.ProviderName;

public class SimulatedProviderFailureException extends RuntimeException {

    private final ProviderName provider;

    public SimulatedProviderFailureException(ProviderName provider) {
        super("Simulated failure of provider " + provider);
        this.provider = provider;
    }

    public ProviderName provider() {
        return provider;
    }
}
