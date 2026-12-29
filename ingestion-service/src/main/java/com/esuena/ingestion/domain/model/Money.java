package com.esuena.ingestion.domain.model;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.regex.Pattern;

public record Money(BigDecimal amount, String currency) {

    private static final Pattern ISO_4217_CURRENCY = Pattern.compile("[A-Z]{3}");

    // A provider amount like 1e999999999 is a short token that takes gigabytes once rounded to cents or
    // written out. Counting digits first (cheap) turns it into one skipped record instead of a crashed JVM.
    private static final int MAXIMUM_DIGITS_ON_EACH_SIDE_OF_THE_DECIMAL_POINT = 15;

    public Money {
        Objects.requireNonNull(amount, "The amount is required");
        Objects.requireNonNull(currency, "The currency is required");
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("A price cannot be negative: " + amount);
        }
        if (hasTooManyDigits(amount)) {
            throw new IllegalArgumentException("A price cannot have that many digits: " + amount);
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

    private static boolean hasTooManyDigits(BigDecimal amount) {
        BigDecimal amountWithoutTrailingZeros = amount.stripTrailingZeros();
        long digitsBeforeDecimalPoint =
                (long) amountWithoutTrailingZeros.precision() - amountWithoutTrailingZeros.scale();
        long digitsAfterDecimalPoint = Math.max(amountWithoutTrailingZeros.scale(), 0);
        return digitsBeforeDecimalPoint > MAXIMUM_DIGITS_ON_EACH_SIDE_OF_THE_DECIMAL_POINT
                || digitsAfterDecimalPoint > MAXIMUM_DIGITS_ON_EACH_SIDE_OF_THE_DECIMAL_POINT;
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
