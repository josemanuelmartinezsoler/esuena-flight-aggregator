package com.esuena.search.domain.model;

import java.math.BigDecimal;

// A price like 1e999999999 is one short token, but writing it out in full takes about a gigabyte.
// Checking the digit counts first (cheap) keeps such values away from toPlainString and the database.
public final class PriceMagnitude {

    // Prices are stored as NUMERIC(12, 2); 15 digits on each side leaves room for any real filter.
    static final int MAXIMUM_DIGITS_BEFORE_DECIMAL_POINT = 15;
    static final int MAXIMUM_DIGITS_AFTER_DECIMAL_POINT = 15;

    private PriceMagnitude() {
    }

    public static boolean isReasonable(BigDecimal price) {
        BigDecimal priceWithoutTrailingZeros = price.stripTrailingZeros();
        long digitsBeforeDecimalPoint =
                (long) priceWithoutTrailingZeros.precision() - priceWithoutTrailingZeros.scale();
        long digitsAfterDecimalPoint = Math.max(priceWithoutTrailingZeros.scale(), 0);
        return digitsBeforeDecimalPoint <= MAXIMUM_DIGITS_BEFORE_DECIMAL_POINT
                && digitsAfterDecimalPoint <= MAXIMUM_DIGITS_AFTER_DECIMAL_POINT;
    }
}
