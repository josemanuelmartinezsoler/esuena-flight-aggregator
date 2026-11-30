package com.esuena.ingestion.domain.model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

// Canonical carrier + flight numbers + all airports + departure times, hashed (SHA-256). Price and provider are NOT in the key.
public record DedupKey(String value) implements Comparable<DedupKey> {

    private static final Pattern SHA_256_HEX = Pattern.compile("[0-9a-f]{64}");

    private static final String PART_SEPARATOR = "|";
    private static final String VALUE_SEPARATOR = ",";

    public DedupKey {
        Objects.requireNonNull(value, "The dedup key is required");
        if (!SHA_256_HEX.matcher(value).matches()) {
            throw new IllegalArgumentException("The dedup key must be a hexadecimal SHA-256");
        }
    }

    public static DedupKey of(Itinerary itinerary) {
        String canonicalDescription = describeCanonically(itinerary);
        return new DedupKey(sha256Hex(canonicalDescription));
    }

    static String describeCanonically(Itinerary itinerary) {
        StringBuilder description = new StringBuilder();
        description.append("carrier=").append(itinerary.carrier().value());
        description.append(PART_SEPARATOR).append("flights=").append(String.join(VALUE_SEPARATOR, itinerary.flightNumbers()));
        description.append(PART_SEPARATOR).append("route=").append(joinAirports(itinerary.routeAirports()));
        description.append(PART_SEPARATOR).append("departures=").append(joinInstants(itinerary.departureTimes()));
        return description.toString();
    }

    private static String joinAirports(List<AirportCode> airports) {
        StringBuilder joined = new StringBuilder();
        for (AirportCode airport : airports) {
            appendWithSeparator(joined, airport.value());
        }
        return joined.toString();
    }

    private static String joinInstants(List<Instant> instants) {
        StringBuilder joined = new StringBuilder();
        for (Instant instant : instants) {
            appendWithSeparator(joined, instant.toString());
        }
        return joined.toString();
    }

    private static void appendWithSeparator(StringBuilder joined, String value) {
        if (!joined.isEmpty()) {
            joined.append(VALUE_SEPARATOR);
        }
        joined.append(value);
    }

    private static String sha256Hex(String text) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] digest = sha256.digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("The JVM does not support SHA-256", impossible);
        }
    }

    @Override
    public int compareTo(DedupKey other) {
        return value.compareTo(other.value);
    }

    @Override
    public String toString() {
        return value;
    }
}
