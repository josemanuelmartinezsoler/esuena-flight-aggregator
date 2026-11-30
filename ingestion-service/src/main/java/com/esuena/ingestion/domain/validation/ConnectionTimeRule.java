package com.esuena.ingestion.domain.validation;

import com.esuena.ingestion.domain.model.Connection;
import com.esuena.ingestion.domain.model.Itinerary;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

public final class ConnectionTimeRule implements ItineraryRule {

    private final ConnectionTimeLimits limits;

    public ConnectionTimeRule(ConnectionTimeLimits limits) {
        this.limits = Objects.requireNonNull(limits, "The connection limits are required");
    }

    @Override
    public Optional<RejectionReason> findViolation(Itinerary itinerary) {
        for (Connection connection : itinerary.connections()) {
            Optional<RejectionReason> violation = checkLayover(connection.layover());
            if (violation.isPresent()) {
                return violation;
            }
        }
        return Optional.empty();
    }

    private Optional<RejectionReason> checkLayover(Duration layover) {
        if (layover.isNegative()) {
            return Optional.of(RejectionReason.NEGATIVE_CONNECTION);
        }
        if (layover.compareTo(limits.minimumConnection()) < 0) {
            return Optional.of(RejectionReason.CONNECTION_TOO_SHORT);
        }
        if (layover.compareTo(limits.maximumConnection()) > 0) {
            return Optional.of(RejectionReason.CONNECTION_TOO_LONG);
        }
        return Optional.empty();
    }
}
