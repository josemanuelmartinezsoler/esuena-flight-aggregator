package com.esuena.search.testsupport;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

public final class ItineraryTableFixture {

    private static final String[] ORIGINS = {"MAD", "BCN", "LIS"};
    private static final String[] DESTINATIONS = {"CDG", "AMS", "FCO"};
    private static final String[] CARRIERS = {"IB", "AF", "KL", "U2"};
    private static final BigDecimal MARKUP_MULTIPLIER = new BigDecimal("1.05");
    private static final Instant FIRST_DEPARTURE = Instant.parse("2026-12-01T06:00:00Z");

    private static final String INSERT_ITINERARY = """
            INSERT INTO itinerary (dedup_key, provider, carrier, flight_numbers, origin, destination,
                                   departure_time, arrival_time, stops, segments, base_price, final_price, currency)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0, ?::jsonb, ?, ?, 'EUR')""";

    private final JdbcTemplate superuserJdbcTemplate;
    private int insertedRows = 0;

    public ItineraryTableFixture(PostgreSQLContainer<?> postgres) {
        DriverManagerDataSource superuserDataSource =
                new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        this.superuserJdbcTemplate = new JdbcTemplate(superuserDataSource);
    }

    public static PostgreSQLContainer<?> newPostgresWithItinerarySchema() {
        return new PostgreSQLContainer<>("postgres:16-alpine").withInitScript("db/itinerary-schema.sql");
    }

    public static DriverManagerDataSource dataSource(PostgreSQLContainer<?> postgres) {
        return new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
    }

    public void deleteAllItineraries() {
        superuserJdbcTemplate.update("TRUNCATE itinerary RESTART IDENTITY");
    }

    public void insertVariedItineraries(int howMany) {
        List<Object[]> rows = new ArrayList<>();
        for (int position = 0; position < howMany; position++) {
            String origin = ORIGINS[position % ORIGINS.length];
            String destination = DESTINATIONS[(position / ORIGINS.length) % DESTINATIONS.length];
            String carrier = CARRIERS[position % CARRIERS.length];
            BigDecimal basePrice = BigDecimal.valueOf(50 + (position % 40) * 5L);
            rows.add(rowFor(origin, destination, carrier, basePrice));
        }
        superuserJdbcTemplate.batchUpdate(INSERT_ITINERARY, rows);
    }

    public void insertItinerariesWithBasePrice(int howMany, String basePrice) {
        List<Object[]> rows = new ArrayList<>();
        for (int position = 0; position < howMany; position++) {
            rows.add(rowFor("MAD", "CDG", "IB", new BigDecimal(basePrice)));
        }
        superuserJdbcTemplate.batchUpdate(INSERT_ITINERARY, rows);
    }

    public List<Long> allIdsInSearchOrder() {
        return superuserJdbcTemplate.queryForList("SELECT id FROM itinerary ORDER BY final_price, id", Long.class);
    }

    public int countWhere(String sqlCondition, Object... parameters) {
        Integer matchingRows = superuserJdbcTemplate.queryForObject(
                "SELECT count(*) FROM itinerary WHERE " + sqlCondition, Integer.class, parameters);
        return matchingRows;
    }

    private Object[] rowFor(String origin, String destination, String carrier, BigDecimal basePrice) {
        insertedRows = insertedRows + 1;
        String flightNumber = carrier + (1000 + insertedRows);
        Instant departure = FIRST_DEPARTURE.plusSeconds(insertedRows * 60L);
        Instant arrival = departure.plusSeconds(2 * 3600L);
        BigDecimal finalPrice = basePrice.multiply(MARKUP_MULTIPLIER).setScale(2, RoundingMode.HALF_UP);
        return new Object[]{
                String.format("%064d", insertedRows),
                "ALPHA",
                carrier,
                flightNumber,
                origin,
                destination,
                OffsetDateTime.ofInstant(departure, ZoneOffset.UTC),
                OffsetDateTime.ofInstant(arrival, ZoneOffset.UTC),
                segmentsJson(flightNumber, origin, destination, departure, arrival),
                basePrice,
                finalPrice};
    }

    private String segmentsJson(String flightNumber, String origin, String destination, Instant departure, Instant arrival) {
        return "[{\"flightNumber\":\"" + flightNumber + "\",\"origin\":\"" + origin + "\",\"destination\":\""
                + destination + "\",\"departureTime\":\"" + departure + "\",\"arrivalTime\":\"" + arrival + "\"}]";
    }
}
