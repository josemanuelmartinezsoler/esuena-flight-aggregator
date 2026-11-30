package com.esuena.ingestion.domain.model;

import java.util.Objects;
import java.util.regex.Pattern;

public record CarrierCode(String value) {

    private static final Pattern TWO_UPPERCASE_ALPHANUMERICS = Pattern.compile("[A-Z0-9]{2}");

    public CarrierCode {
        Objects.requireNonNull(value, "The airline code is required");
        if (!TWO_UPPERCASE_ALPHANUMERICS.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid IATA airline code: '" + value + "'");
        }
    }

    public static CarrierCode of(String rawValue) {
        Objects.requireNonNull(rawValue, "The airline code is required");
        return new CarrierCode(rawValue.trim().toUpperCase());
    }

    @Override
    public String toString() {
        return value;
    }
}
