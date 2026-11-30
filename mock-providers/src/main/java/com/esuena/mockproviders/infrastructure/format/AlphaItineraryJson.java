package com.esuena.mockproviders.infrastructure.format;

import java.math.BigDecimal;
import java.util.List;

public record AlphaItineraryJson(
        String id,
        String carrier,
        BigDecimal totalPrice,
        String currency,
        List<AlphaSegmentJson> segments) {
}
