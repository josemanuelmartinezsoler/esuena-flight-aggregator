package com.esuena.ingestion.domain.dedup;

import com.esuena.ingestion.domain.TestItineraries;
import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.ProviderName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ItineraryDeduplicatorTest {

    private final ItineraryDeduplicator deduplicator = new ItineraryDeduplicator();

    @Test
    void keepsTheCheapestItineraryWhenTwoProvidersReturnTheSameFlight() {
        // given
        Itinerary alphaOffer = TestItineraries.madridToAmsterdamViaParis(ProviderName.ALPHA, "150.00");
        Itinerary betaOffer = TestItineraries.madridToAmsterdamViaParis(ProviderName.BETA, "120.50");
        Itinerary gammaOffer = TestItineraries.madridToAmsterdamViaParis(ProviderName.GAMMA, "130.00");

        // when
        List<Itinerary> uniqueItineraries = deduplicator.keepCheapestPerDedupKey(List.of(alphaOffer, betaOffer, gammaOffer));

        // then
        assertThat(uniqueItineraries).containsExactly(betaOffer);
    }

    @Test
    void keepsDifferentJourneysSeparately() {
        // given
        Itinerary withConnection = TestItineraries.madridToAmsterdamViaParis(ProviderName.ALPHA, "150.00");
        Itinerary direct = TestItineraries.directMadridToParis(ProviderName.ALPHA, "90.00");

        // when
        List<Itinerary> uniqueItineraries = deduplicator.keepCheapestPerDedupKey(List.of(withConnection, direct));

        // then
        assertThat(uniqueItineraries).containsExactly(withConnection, direct);
    }

    @Test
    void keepsTheFirstOfferWhenTwoProvidersTieOnPrice() {
        // given
        Itinerary alphaOffer = TestItineraries.directMadridToParis(ProviderName.ALPHA, "90.00");
        Itinerary betaOffer = TestItineraries.directMadridToParis(ProviderName.BETA, "90.00");

        // when
        List<Itinerary> uniqueItineraries = deduplicator.keepCheapestPerDedupKey(List.of(alphaOffer, betaOffer));

        // then
        assertThat(uniqueItineraries).containsExactly(alphaOffer);
    }
}
