package com.esuena.ingestion.domain.validation;

import java.time.Duration;
import java.util.Objects;

public record ConnectionTimeLimits(Duration minimumConnection, Duration maximumConnection) {

    public static final ConnectionTimeLimits STANDARD =
            new ConnectionTimeLimits(Duration.ofMinutes(30), Duration.ofHours(24));

    public ConnectionTimeLimits {
        Objects.requireNonNull(minimumConnection, "The minimum connection is required");
        Objects.requireNonNull(maximumConnection, "The maximum connection is required");
        if (minimumConnection.isNegative()) {
            throw new IllegalArgumentException("The minimum connection cannot be negative");
        }
        if (maximumConnection.compareTo(minimumConnection) < 0) {
            throw new IllegalArgumentException("The maximum connection cannot be lower than the minimum");
        }
    }
}
