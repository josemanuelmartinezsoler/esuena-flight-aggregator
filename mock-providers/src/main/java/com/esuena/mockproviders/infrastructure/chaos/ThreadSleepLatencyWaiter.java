package com.esuena.mockproviders.infrastructure.chaos;

import com.esuena.mockproviders.application.port.LatencyWaiter;

import java.time.Duration;

public class ThreadSleepLatencyWaiter implements LatencyWaiter {

    @Override
    public void waitFor(Duration latency) {
        if (latency.isZero() || latency.isNegative()) {
            return;
        }
        try {
            Thread.sleep(latency);
        } catch (InterruptedException interruption) {
            Thread.currentThread().interrupt();
        }
    }
}
