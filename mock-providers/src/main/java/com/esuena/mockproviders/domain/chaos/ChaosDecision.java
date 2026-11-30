package com.esuena.mockproviders.domain.chaos;

import java.time.Duration;

public record ChaosDecision(Duration latency, boolean shouldFail) {
}
