package com.esuena.ingestion.domain.validation;

import com.esuena.ingestion.domain.model.Itinerary;

import java.util.Optional;

public interface ItineraryRule {

    Optional<RejectionReason> findViolation(Itinerary itinerary);
}
