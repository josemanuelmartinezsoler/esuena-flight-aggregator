package com.esuena.mockproviders.domain.catalog;

import java.time.LocalDate;
import java.util.Objects;

public record CatalogGenerationSettings(int itinerariesPerProvider, long seed, LocalDate referenceDate) {

    public CatalogGenerationSettings {
        if (itinerariesPerProvider < 1) {
            throw new IllegalArgumentException("itinerariesPerProvider must be at least 1");
        }
        Objects.requireNonNull(referenceDate, "referenceDate");
    }
}
