package com.esuena.search.domain.model;

import java.math.BigDecimal;
import java.util.Objects;

public record PageCursor(BigDecimal lastFinalPrice, long lastId) {

    public PageCursor {
        Objects.requireNonNull(lastFinalPrice, "The cursor price is required");
        if (lastFinalPrice.signum() < 0) {
            throw new IllegalArgumentException("The cursor price cannot be negative");
        }
        if (lastId < 1) {
            throw new IllegalArgumentException("The cursor id must be positive");
        }
    }

    public static PageCursor after(ItinerarySummary lastItineraryOfThePage) {
        return new PageCursor(lastItineraryOfThePage.finalPrice(), lastItineraryOfThePage.id());
    }
}
