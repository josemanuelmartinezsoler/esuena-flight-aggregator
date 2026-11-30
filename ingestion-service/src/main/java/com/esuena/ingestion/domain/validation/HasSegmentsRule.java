package com.esuena.ingestion.domain.validation;

import com.esuena.ingestion.domain.model.Itinerary;

import java.util.Optional;

public final class HasSegmentsRule implements ItineraryRule {

    @Override
    public Optional<RejectionReason> findViolation(Itinerary itinerary) {
        if (itinerary.hasNoSegments()) {
            return Optional.of(RejectionReason.NO_SEGMENTS);
        }
        return Optional.empty();
    }
}
