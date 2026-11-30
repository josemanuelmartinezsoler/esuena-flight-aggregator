package com.esuena.mockproviders.application.port;

import java.time.Duration;

public interface LatencyWaiter {

    void waitFor(Duration latency);
}
