package com.esuena.ingestion.domain.validation;

import com.esuena.ingestion.domain.TestItineraries;
import com.esuena.ingestion.domain.model.FlightSegment;
import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.ProviderName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ItineraryValidatorTest {

    private static final FlightSegment MADRID_TO_PARIS = TestItineraries.segment("AF1001", "MAD", "CDG",
            Instant.parse("2026-12-01T08:30:00Z"), Instant.parse("2026-12-01T10:35:00Z"));

    private final ItineraryValidator validator = ItineraryValidator.withStandardRules(ConnectionTimeLimits.STANDARD);

    @Test
    void acceptsADirectFlightAndAValidConnection() {
        // given
        Itinerary direct = TestItineraries.directMadridToParis(ProviderName.ALPHA, "90.00");
        Itinerary withValidConnection = TestItineraries.madridToAmsterdamViaParis(ProviderName.ALPHA, "150.00");

        // when
        ValidationOutcome outcome = validator.validate(List.of(direct, withValidConnection));

        // then
        assertThat(outcome.validItineraries()).containsExactly(direct, withValidConnection);
        assertThat(outcome.rejectedCount()).isZero();
    }

    @Test
    void rejectsADeadLegWhereTheNextFlightLeavesFromAnotherAirport() {
        // given
        FlightSegment fromOrly = TestItineraries.segment("AF1240", "ORY", "AMS",
                Instant.parse("2026-12-01T12:00:00Z"), Instant.parse("2026-12-01T13:20:00Z"));
        Itinerary deadLeg = withSecondSegment(fromOrly);

        // when
        ValidationOutcome outcome = validator.validate(List.of(deadLeg));

        // then
        assertThat(outcome.validItineraries()).isEmpty();
        assertThat(outcome.rejectionsFor(RejectionReason.DEAD_LEG)).isEqualTo(1);
    }

    @Test
    void rejectsAConnectionThatDepartsBeforeThePreviousFlightLands() {
        // given
        Itinerary negativeConnection = withSecondSegmentDepartingAt("2026-12-01T10:00:00Z");

        // when
        ValidationOutcome outcome = validator.validate(List.of(negativeConnection));

        // then
        assertThat(outcome.rejectionsFor(RejectionReason.NEGATIVE_CONNECTION)).isEqualTo(1);
    }

    @Test
    void rejectsAConnectionShorterThanThirtyMinutes() {
        // given
        Itinerary tooShort = withSecondSegmentDepartingAt("2026-12-01T11:04:00Z");

        // when
        ValidationOutcome outcome = validator.validate(List.of(tooShort));

        // then
        assertThat(outcome.rejectionsFor(RejectionReason.CONNECTION_TOO_SHORT)).isEqualTo(1);
    }

    @Test
    void rejectsAConnectionLongerThanTwentyFourHours() {
        // given
        Itinerary tooLong = withSecondSegmentDepartingAt("2026-12-02T10:36:00Z");

        // when
        ValidationOutcome outcome = validator.validate(List.of(tooLong));

        // then
        assertThat(outcome.rejectionsFor(RejectionReason.CONNECTION_TOO_LONG)).isEqualTo(1);
    }

    @Test
    void acceptsConnectionsOfExactlyThirtyMinutesAndExactlyTwentyFourHours() {
        // given
        Itinerary exactlyThirtyMinutes = withSecondSegmentDepartingAt("2026-12-01T11:05:00Z");
        Itinerary exactlyOneDay = withSecondSegmentDepartingAt("2026-12-02T10:35:00Z");

        // when
        ValidationOutcome outcome = validator.validate(List.of(exactlyThirtyMinutes, exactlyOneDay));

        // then
        assertThat(outcome.validItineraries()).containsExactly(exactlyThirtyMinutes, exactlyOneDay);
    }

    @Test
    void rejectsAnItineraryWithoutSegments() {
        // given
        Itinerary empty = TestItineraries.itinerary(ProviderName.BETA, "IB", "50.00", List.of());

        // when
        ValidationOutcome outcome = validator.validate(List.of(empty));

        // then
        assertThat(outcome.rejectionsFor(RejectionReason.NO_SEGMENTS)).isEqualTo(1);
    }

    @Test
    void countsRejectionsByReasonAndKeepsTheGoodOnes() {
        // given
        Itinerary good = TestItineraries.directMadridToParis(ProviderName.ALPHA, "90.00");
        Itinerary tooShort = withSecondSegmentDepartingAt("2026-12-01T10:50:00Z");
        Itinerary alsoTooShort = withSecondSegmentDepartingAt("2026-12-01T10:55:00Z");

        // when
        ValidationOutcome outcome = validator.validate(List.of(good, tooShort, alsoTooShort));

        // then
        assertThat(outcome.validItineraries()).containsExactly(good);
        assertThat(outcome.rejectionsFor(RejectionReason.CONNECTION_TOO_SHORT)).isEqualTo(2);
        assertThat(outcome.rejectedCount()).isEqualTo(2);
    }

    private static Itinerary withSecondSegmentDepartingAt(String isoDepartureTime) {
        Instant departure = Instant.parse(isoDepartureTime);
        FlightSegment parisToAmsterdam = TestItineraries.segment("AF1240", "CDG", "AMS",
                departure, departure.plusSeconds(80 * 60));
        return withSecondSegment(parisToAmsterdam);
    }

    private static Itinerary withSecondSegment(FlightSegment secondSegment) {
        return TestItineraries.itinerary(ProviderName.ALPHA, "AF", "150.00", List.of(MADRID_TO_PARIS, secondSegment));
    }
}
