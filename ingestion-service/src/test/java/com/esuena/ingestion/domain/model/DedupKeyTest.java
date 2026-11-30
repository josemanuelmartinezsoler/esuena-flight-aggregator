package com.esuena.ingestion.domain.model;

import com.esuena.ingestion.domain.TestItineraries;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DedupKeyTest {

    @Test
    void producesAlwaysTheSameHashForTheSameJourney() {
        // given
        Itinerary itinerary = TestItineraries.madridToAmsterdamViaParis(ProviderName.ALPHA, "123.45");

        // when
        DedupKey dedupKey = itinerary.dedupKey();

        // then
        assertThat(dedupKey.value()).isEqualTo("d468bfe1ab7a3e75f56af26a769ad680a544c182a7d06567d4a7c3f2344827f4");
    }

    @Test
    void ignoresProviderAndPriceBecauseTheyAreWhatChangesBetweenOffersOfTheSameJourney() {
        // given
        Itinerary alphaOffer = TestItineraries.madridToAmsterdamViaParis(ProviderName.ALPHA, "123.45");
        Itinerary gammaOffer = TestItineraries.madridToAmsterdamViaParis(ProviderName.GAMMA, "99.99");

        // when / then
        assertThat(gammaOffer.dedupKey()).isEqualTo(alphaOffer.dedupKey());
    }

    @Test
    void changesWhenTheDepartureTimeChanges() {
        // given
        Itinerary morningFlight = TestItineraries.directMadridToParis(ProviderName.ALPHA, "80.00");
        FlightSegment laterSegment = TestItineraries.segment("AF1001", "MAD", "CDG",
                Instant.parse("2026-12-01T09:30:00Z"), Instant.parse("2026-12-01T11:35:00Z"));
        Itinerary laterFlight = TestItineraries.itinerary(ProviderName.ALPHA, "AF", "80.00", List.of(laterSegment));

        // when / then
        assertThat(laterFlight.dedupKey()).isNotEqualTo(morningFlight.dedupKey());
    }

    @Test
    void changesWhenTheFlightNumberChanges() {
        // given
        Itinerary original = TestItineraries.directMadridToParis(ProviderName.ALPHA, "80.00");
        FlightSegment otherFlight = TestItineraries.segment("AF2002", "MAD", "CDG",
                TestItineraries.MADRID_DEPARTURE, TestItineraries.PARIS_ARRIVAL);
        Itinerary withOtherFlightNumber = TestItineraries.itinerary(ProviderName.ALPHA, "AF", "80.00", List.of(otherFlight));

        // when / then
        assertThat(withOtherFlightNumber.dedupKey()).isNotEqualTo(original.dedupKey());
    }
}
