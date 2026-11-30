package com.esuena.mockproviders.domain.catalog;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

public record FlightPlan(String carrierCode, List<FlightSegment> segments, BigDecimal baseFare) {

    public FlightPlan {
        Objects.requireNonNull(carrierCode, "carrierCode");
        Objects.requireNonNull(baseFare, "baseFare");
        segments = List.copyOf(segments);
        if (segments.isEmpty()) {
            throw new IllegalArgumentException("A flight plan needs at least one leg");
        }
    }
}
