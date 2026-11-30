package com.esuena.mockproviders.domain.catalog;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

public final class FlightPlanFactory {

    private static final int FIRST_DEPARTURE_DAY_OFFSET = 1;
    private static final int LAST_DEPARTURE_DAY_OFFSET = 30;
    private static final int EARLIEST_DEPARTURE_HOUR = 6;
    private static final int LATEST_DEPARTURE_HOUR = 22;

    private static final int SHORTEST_FLIGHT_MINUTES = 55;
    private static final int LONGEST_FLIGHT_MINUTES = 240;

    private static final int SHORTEST_VALID_LAYOVER_MINUTES = 45;
    private static final int LONGEST_VALID_LAYOVER_MINUTES = 300;
    private static final int MOST_NEGATIVE_LAYOVER_MINUTES = -90;
    private static final int LEAST_NEGATIVE_LAYOVER_MINUTES = -5;
    private static final int SHORTEST_TOO_SHORT_LAYOVER_MINUTES = 5;
    private static final int LONGEST_TOO_SHORT_LAYOVER_MINUTES = 29;
    private static final int SHORTEST_TOO_LONG_LAYOVER_MINUTES = 24 * 60 + 1;
    private static final int LONGEST_TOO_LONG_LAYOVER_MINUTES = 30 * 60;

    private static final int MINIMUM_FARE_CENTS = 3_900;
    private static final int FARE_CENTS_PER_SEGMENT = 3_500;
    private static final int MAXIMUM_SEASONAL_SURCHARGE_CENTS = 26_000;

    private final LocalDate referenceDate;
    private final ConnectionScenarioPicker connectionScenarioPicker;

    public FlightPlanFactory(LocalDate referenceDate, ConnectionScenarioPicker connectionScenarioPicker) {
        this.referenceDate = referenceDate;
        this.connectionScenarioPicker = connectionScenarioPicker;
    }

    public FlightPlan createFlightPlan(RandomGenerator random) {
        String carrierCode = pickRandomElement(EuropeanTravelReferenceData.CARRIER_CODES, random);
        int segmentCount = pickSegmentCount(random);
        List<String> plannedAirports = pickDistinctAirports(segmentCount + 1, random);
        List<FlightSegment> segments = buildChainedSegments(carrierCode, plannedAirports, random);
        BigDecimal baseFare = computeBaseFare(segmentCount, random);
        return new FlightPlan(carrierCode, segments, baseFare);
    }

    private List<FlightSegment> buildChainedSegments(
            String carrierCode, List<String> plannedAirports, RandomGenerator random) {
        int segmentCount = plannedAirports.size() - 1;
        List<FlightSegment> segments = new ArrayList<>();

        String originAirport = plannedAirports.get(0);
        Instant departureTime = pickFirstDepartureTime(random);

        for (int segmentIndex = 0; segmentIndex < segmentCount; segmentIndex++) {
            String destinationAirport = plannedAirports.get(segmentIndex + 1);
            Instant arrivalTime = departureTime.plus(pickFlightDuration(random));
            String flightNumber = createFlightNumber(carrierCode, random);
            segments.add(new FlightSegment(
                    carrierCode, flightNumber, originAirport, destinationAirport, departureTime, arrivalTime));

            boolean isLastSegment = segmentIndex == segmentCount - 1;
            if (!isLastSegment) {
                ConnectionScenario scenario = connectionScenarioPicker.pickScenario(random);
                departureTime = arrivalTime.plus(pickLayover(scenario, random));
                String nextDestination = plannedAirports.get(segmentIndex + 2);
                originAirport = pickNextOriginAirport(scenario, destinationAirport, nextDestination, random);
            }
        }
        return segments;
    }

    private int pickSegmentCount(RandomGenerator random) {
        int percentile = random.nextInt(100);
        if (percentile < 50) {
            return 1;
        }
        if (percentile < 85) {
            return 2;
        }
        return 3;
    }

    private List<String> pickDistinctAirports(int airportCount, RandomGenerator random) {
        List<String> airports = new ArrayList<>();
        while (airports.size() < airportCount) {
            String candidateAirport = pickRandomElement(EuropeanTravelReferenceData.AIRPORT_CODES, random);
            if (!airports.contains(candidateAirport)) {
                airports.add(candidateAirport);
            }
        }
        return airports;
    }

    private Instant pickFirstDepartureTime(RandomGenerator random) {
        int dayOffset = randomBetweenInclusive(FIRST_DEPARTURE_DAY_OFFSET, LAST_DEPARTURE_DAY_OFFSET, random);
        int hour = randomBetweenInclusive(EARLIEST_DEPARTURE_HOUR, LATEST_DEPARTURE_HOUR, random);
        int minute = random.nextInt(12) * 5;
        LocalDateTime departure = referenceDate.plusDays(dayOffset).atTime(hour, minute);
        return departure.toInstant(ZoneOffset.UTC);
    }

    private Duration pickFlightDuration(RandomGenerator random) {
        int minutes = randomBetweenInclusive(SHORTEST_FLIGHT_MINUTES, LONGEST_FLIGHT_MINUTES, random);
        int roundedMinutes = (minutes / 5) * 5;
        return Duration.ofMinutes(roundedMinutes);
    }

    private Duration pickLayover(ConnectionScenario scenario, RandomGenerator random) {
        int layoverMinutes = switch (scenario) {
            case VALID_CONNECTION, DEAD_LEG -> randomBetweenInclusive(
                    SHORTEST_VALID_LAYOVER_MINUTES, LONGEST_VALID_LAYOVER_MINUTES, random);
            case NEGATIVE_CONNECTION_TIME -> randomBetweenInclusive(
                    MOST_NEGATIVE_LAYOVER_MINUTES, LEAST_NEGATIVE_LAYOVER_MINUTES, random);
            case TOO_SHORT_CONNECTION -> randomBetweenInclusive(
                    SHORTEST_TOO_SHORT_LAYOVER_MINUTES, LONGEST_TOO_SHORT_LAYOVER_MINUTES, random);
            case TOO_LONG_CONNECTION -> randomBetweenInclusive(
                    SHORTEST_TOO_LONG_LAYOVER_MINUTES, LONGEST_TOO_LONG_LAYOVER_MINUTES, random);
        };
        return Duration.ofMinutes(layoverMinutes);
    }

    private String pickNextOriginAirport(
            ConnectionScenario scenario, String previousArrivalAirport, String nextDestination, RandomGenerator random) {
        if (scenario != ConnectionScenario.DEAD_LEG) {
            return previousArrivalAirport;
        }
        String wrongOriginAirport = previousArrivalAirport;
        while (wrongOriginAirport.equals(previousArrivalAirport) || wrongOriginAirport.equals(nextDestination)) {
            wrongOriginAirport = pickRandomElement(EuropeanTravelReferenceData.AIRPORT_CODES, random);
        }
        return wrongOriginAirport;
    }

    private String createFlightNumber(String carrierCode, RandomGenerator random) {
        int number = randomBetweenInclusive(100, 9999, random);
        return carrierCode + number;
    }

    private BigDecimal computeBaseFare(int segmentCount, RandomGenerator random) {
        int seasonalSurchargeCents = random.nextInt(MAXIMUM_SEASONAL_SURCHARGE_CENTS + 1);
        long fareCents = MINIMUM_FARE_CENTS + (long) FARE_CENTS_PER_SEGMENT * segmentCount + seasonalSurchargeCents;
        return BigDecimal.valueOf(fareCents, 2);
    }

    private static int randomBetweenInclusive(int lowest, int highest, RandomGenerator random) {
        return lowest + random.nextInt(highest - lowest + 1);
    }

    private static String pickRandomElement(List<String> options, RandomGenerator random) {
        return options.get(random.nextInt(options.size()));
    }
}
