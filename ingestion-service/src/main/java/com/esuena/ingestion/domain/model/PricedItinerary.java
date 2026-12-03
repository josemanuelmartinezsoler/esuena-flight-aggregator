package com.esuena.ingestion.domain.model;

import java.util.Objects;

public record PricedItinerary(Itinerary itinerary, Money finalPrice) {

    public PricedItinerary {
        Objects.requireNonNull(itinerary, "The itinerary is required");
        Objects.requireNonNull(finalPrice, "The final price is required");
    }

    public DedupKey dedupKey() {
        return itinerary.dedupKey();
    }

    public Money basePrice() {
        return itinerary.basePrice();
    }

    public boolean isCheaperThan(PricedItinerary other) {
        return finalPrice.isCheaperThan(other.finalPrice);
    }
}
