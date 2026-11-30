package com.esuena.mockproviders.domain.chaos;

public record ChaosSettings(long minimumLatencyMillis, long maximumLatencyMillis, double errorRate) {

    public ChaosSettings {
        if (minimumLatencyMillis < 0) {
            throw new IllegalArgumentException("The minimum latency cannot be negative");
        }
        if (minimumLatencyMillis > maximumLatencyMillis) {
            throw new IllegalArgumentException("The minimum latency (" + minimumLatencyMillis
                    + " ms) cannot be greater than the maximum (" + maximumLatencyMillis + " ms)");
        }
        if (errorRate < 0.0 || errorRate > 1.0) {
            throw new IllegalArgumentException("The error rate must be between 0.0 and 1.0, and it is " + errorRate);
        }
    }

    public static ChaosSettings wellBehaved() {
        return new ChaosSettings(0, 0, 0.0);
    }
}
