package com.esuena.mockproviders.domain.chaos;

import java.time.Duration;
import java.util.random.RandomGenerator;

public final class ChaosSimulator {

    private final ChaosSettings settings;
    private final RandomGenerator random;

    public ChaosSimulator(ChaosSettings settings, RandomGenerator random) {
        this.settings = settings;
        this.random = random;
    }

    public ChaosDecision decideNextCall() {
        Duration latency = pickLatency();
        boolean shouldFail = rollForFailure();
        return new ChaosDecision(latency, shouldFail);
    }

    public ChaosSettings settings() {
        return settings;
    }

    private Duration pickLatency() {
        long latencyRangeWidth = settings.maximumLatencyMillis() - settings.minimumLatencyMillis();
        long extraMillis = random.nextLong(latencyRangeWidth + 1);
        return Duration.ofMillis(settings.minimumLatencyMillis() + extraMillis);
    }

    private boolean rollForFailure() {
        return random.nextDouble() < settings.errorRate();
    }
}
