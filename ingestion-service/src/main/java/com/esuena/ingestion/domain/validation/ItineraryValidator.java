package com.esuena.ingestion.domain.validation;

import com.esuena.ingestion.domain.model.Itinerary;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class ItineraryValidator {

    private final List<ItineraryRule> rules;

    public ItineraryValidator(List<ItineraryRule> rules) {
        this.rules = List.copyOf(rules);
    }

    public static ItineraryValidator withStandardRules(ConnectionTimeLimits connectionTimeLimits) {
        List<ItineraryRule> standardRules = new ArrayList<>();
        standardRules.add(new HasSegmentsRule());
        standardRules.add(new NoDeadLegsRule());
        standardRules.add(new ConnectionTimeRule(connectionTimeLimits));
        return new ItineraryValidator(standardRules);
    }

    public ValidationOutcome validate(List<Itinerary> itineraries) {
        List<Itinerary> validItineraries = new ArrayList<>();
        Map<RejectionReason, Integer> rejectionsByReason = new EnumMap<>(RejectionReason.class);

        for (Itinerary itinerary : itineraries) {
            Optional<RejectionReason> violation = findFirstViolation(itinerary);
            if (violation.isPresent()) {
                countRejection(violation.get(), rejectionsByReason);
            } else {
                validItineraries.add(itinerary);
            }
        }
        return new ValidationOutcome(validItineraries, rejectionsByReason);
    }

    private Optional<RejectionReason> findFirstViolation(Itinerary itinerary) {
        for (ItineraryRule rule : rules) {
            Optional<RejectionReason> violation = rule.findViolation(itinerary);
            if (violation.isPresent()) {
                return violation;
            }
        }
        return Optional.empty();
    }

    private void countRejection(RejectionReason reason, Map<RejectionReason, Integer> rejectionsByReason) {
        int rejectionsSoFar = rejectionsByReason.getOrDefault(reason, 0);
        rejectionsByReason.put(reason, rejectionsSoFar + 1);
    }
}
