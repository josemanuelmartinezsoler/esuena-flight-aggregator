package com.esuena.mockproviders.domain.catalog;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

final class ItineraryInspector {

    private static final Duration MINIMUM_VALID_CONNECTION = Duration.ofMinutes(30);
    private static final Duration MAXIMUM_VALID_CONNECTION = Duration.ofHours(24);

    private ItineraryInspector() {
    }

    static String sameFlightsFingerprint(ProviderItinerary itinerary) {
        StringBuilder fingerprint = new StringBuilder(itinerary.carrierCode());
        for (FlightSegment segment : itinerary.segments()) {
            fingerprint.append('/')
                    .append(segment.flightNumber()).append(' ')
                    .append(segment.originAirport()).append('-').append(segment.destinationAirport()).append(' ')
                    .append(segment.departureTime());
        }
        return fingerprint.toString();
    }

    static boolean hasDeadLeg(ProviderItinerary itinerary) {
        List<FlightSegment> segments = itinerary.segments();
        for (int index = 0; index < segments.size() - 1; index++) {
            String arrivalAirport = segments.get(index).destinationAirport();
            String nextDepartureAirport = segments.get(index + 1).originAirport();
            if (!arrivalAirport.equals(nextDepartureAirport)) {
                return true;
            }
        }
        return false;
    }

    static boolean hasNegativeConnection(ProviderItinerary itinerary) {
        for (Duration connection : connectionTimes(itinerary)) {
            if (connection.isNegative()) {
                return true;
            }
        }
        return false;
    }

    static boolean hasTooShortConnection(ProviderItinerary itinerary) {
        for (Duration connection : connectionTimes(itinerary)) {
            boolean isNotNegative = !connection.isNegative();
            if (isNotNegative && connection.compareTo(MINIMUM_VALID_CONNECTION) < 0) {
                return true;
            }
        }
        return false;
    }

    static boolean hasTooLongConnection(ProviderItinerary itinerary) {
        for (Duration connection : connectionTimes(itinerary)) {
            if (connection.compareTo(MAXIMUM_VALID_CONNECTION) > 0) {
                return true;
            }
        }
        return false;
    }

    private static List<Duration> connectionTimes(ProviderItinerary itinerary) {
        List<FlightSegment> segments = itinerary.segments();
        List<Duration> connections = new ArrayList<>();
        for (int index = 0; index < segments.size() - 1; index++) {
            connections.add(Duration.between(segments.get(index).arrivalTime(), segments.get(index + 1).departureTime()));
        }
        return connections;
    }
}
