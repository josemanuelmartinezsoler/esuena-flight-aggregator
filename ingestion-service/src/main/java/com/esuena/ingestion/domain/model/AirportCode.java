package com.esuena.ingestion.domain.model;

import java.util.Objects;
import java.util.regex.Pattern;

public record AirportCode(String value) {

    private static final Pattern THREE_UPPERCASE_LETTERS = Pattern.compile("[A-Z]{3}");

    public AirportCode {
        Objects.requireNonNull(value, "The airport code is required");
        if (!THREE_UPPERCASE_LETTERS.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid IATA airport code: '" + value + "'");
        }
    }

    public static AirportCode of(String rawValue) {
        Objects.requireNonNull(rawValue, "The airport code is required");
        return new AirportCode(rawValue.trim().toUpperCase());
    }

    @Override
    public String toString() {
        return value;
    }
}
