package com.esuena.ingestion.domain.validation;

import com.esuena.ingestion.domain.model.Connection;
import com.esuena.ingestion.domain.model.Itinerary;

import java.util.Optional;

public final class NoDeadLegsRule implements ItineraryRule {

    @Override
    public Optional<RejectionReason> findViolation(Itinerary itinerary) {
        for (Connection connection : itinerary.connections()) {
            if (connection.changesAirport()) {
                return Optional.of(RejectionReason.DEAD_LEG);
            }
        }
        return Optional.empty();
    }
}
