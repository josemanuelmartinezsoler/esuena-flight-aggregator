package com.esuena.ingestion.infrastructure.provider.alpha;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
record AlphaItineraryJson(
        String id,
        String carrier,
        BigDecimal totalPrice,
        String currency,
        List<AlphaSegmentJson> segments) {
}
