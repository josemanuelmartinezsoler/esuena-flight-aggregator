package com.esuena.search.domain.model;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Pattern;

public record SearchCriteria(String origin, String destination, BigDecimal maxPrice, String carrier, int limit) {

    public static final int DEFAULT_LIMIT = 20;

    public static final int MAXIMUM_LIMIT = 200;

    private static final Pattern AIRPORT_CODE = Pattern.compile("[A-Z]{3}");
    private static final Pattern CARRIER_CODE = Pattern.compile("[A-Z0-9]{2,3}");

    public SearchCriteria {
        origin = normalizeCode(origin);
        destination = normalizeCode(destination);
        carrier = normalizeCode(carrier);
        requireValidAirportCode("origin", origin);
        requireValidAirportCode("destination", destination);
        requireValidCarrierCode(carrier);
        requireValidMaxPrice(maxPrice);
        requireValidLimit(limit);
    }

    public static SearchCriteria withoutFilters(int limit) {
        return new SearchCriteria(null, null, null, null, limit);
    }

    public boolean hasOriginFilter() {
        return origin != null;
    }

    public boolean hasDestinationFilter() {
        return destination != null;
    }

    public boolean hasMaxPriceFilter() {
        return maxPrice != null;
    }

    public boolean hasCarrierFilter() {
        return carrier != null;
    }

    private static String normalizeCode(String rawCode) {
        if (rawCode == null) {
            return null;
        }
        String trimmedCode = rawCode.trim();
        if (trimmedCode.isEmpty()) {
            return null;
        }
        return trimmedCode.toUpperCase(Locale.ROOT);
    }

    private static void requireValidAirportCode(String fieldName, String airportCode) {
        if (airportCode != null && !AIRPORT_CODE.matcher(airportCode).matches()) {
            throw new InvalidSearchCriteriaException(
                    "'" + fieldName + "' must be a 3-letter IATA code (e.g. MAD), not '" + airportCode + "'");
        }
    }

    private static void requireValidCarrierCode(String carrierCode) {
        if (carrierCode != null && !CARRIER_CODE.matcher(carrierCode).matches()) {
            throw new InvalidSearchCriteriaException(
                    "'carrier' must be a 2 or 3 character airline IATA code (e.g. IB), not '" + carrierCode + "'");
        }
    }

    private static void requireValidMaxPrice(BigDecimal maxPrice) {
        if (maxPrice != null && maxPrice.signum() < 0) {
            throw new InvalidSearchCriteriaException("'maxPrice' cannot be negative");
        }
        if (maxPrice != null && !PriceMagnitude.isReasonable(maxPrice)) {
            throw new InvalidSearchCriteriaException("'maxPrice' has too many digits");
        }
    }

    private static void requireValidLimit(int limit) {
        if (limit < 1 || limit > MAXIMUM_LIMIT) {
            throw new InvalidSearchCriteriaException(
                    "'limit' must be between 1 and " + MAXIMUM_LIMIT + ", not " + limit);
        }
    }
}
