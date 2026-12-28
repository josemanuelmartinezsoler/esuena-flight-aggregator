package com.esuena.ingestion.domain.model;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.regex.Pattern;

public record Money(BigDecimal amount, String currency) {

    private static final Pattern ISO_4217_CURRENCY = Pattern.compile("[A-Z]{3}");

    public Money {
        Objects.requireNonNull(amount, "The amount is required");
        Objects.requireNonNull(currency, "The currency is required");
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("A price cannot be negative: " + amount);
        }
        if (!ISO_4217_CURRENCY.matcher(currency).matches()) {
            throw new IllegalArgumentException("Invalid ISO 4217 currency: '" + currency + "'");
        }
    }

    public static Money of(String amount, String currency) {
        return new Money(new BigDecimal(amount), currency);
    }

    public boolean isCheaperThan(Money other) {
        requireSameCurrency(other);
        return amount.compareTo(other.amount) < 0;
    }

    private void requireSameCurrency(Money other) {
        if (!currency.equals(other.currency)) {
            throw new IllegalArgumentException(
                    "Prices in different currencies cannot be compared: " + currency + " and " + other.currency);
        }
    }

    @Override
    public String toString() {
        return amount.toPlainString() + " " + currency;
    }
}
