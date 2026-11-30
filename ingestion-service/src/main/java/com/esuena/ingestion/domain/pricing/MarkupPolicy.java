package com.esuena.ingestion.domain.pricing;

import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.Money;
import com.esuena.ingestion.domain.model.PricedItinerary;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public final class MarkupPolicy {

    public static final BigDecimal DEFAULT_MARKUP_PERCENTAGE = new BigDecimal("5");

    private static final int CENTS_SCALE = 2;
    private static final BigDecimal MAXIMUM_MARKUP_PERCENTAGE = new BigDecimal("100");

    private final BigDecimal markupPercentage;
    private final BigDecimal priceMultiplier;

    public MarkupPolicy(BigDecimal markupPercentage) {
        Objects.requireNonNull(markupPercentage, "The markup percentage is required");
        if (markupPercentage.signum() < 0) {
            throw new IllegalArgumentException("The markup cannot be negative: " + markupPercentage);
        }
        if (markupPercentage.compareTo(MAXIMUM_MARKUP_PERCENTAGE) > 0) {
            throw new IllegalArgumentException("A markup above 100% looks like a configuration error: " + markupPercentage);
        }
        this.markupPercentage = markupPercentage;
        this.priceMultiplier = BigDecimal.ONE.add(markupPercentage.movePointLeft(2));
    }

    public BigDecimal markupPercentage() {
        return markupPercentage;
    }

    public Money applyTo(Money basePrice) {
        BigDecimal finalAmount = basePrice.amount()
                .multiply(priceMultiplier)
                .setScale(CENTS_SCALE, RoundingMode.HALF_UP);
        return new Money(finalAmount, basePrice.currency());
    }

    public PricedItinerary price(Itinerary itinerary) {
        return new PricedItinerary(itinerary, applyTo(itinerary.basePrice()));
    }
}
