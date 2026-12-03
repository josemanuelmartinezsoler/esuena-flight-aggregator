package com.esuena.ingestion.domain.dedup;

import com.esuena.ingestion.domain.TestItineraries;
import com.esuena.ingestion.domain.TestProviderMarkups;
import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.PricedItinerary;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.domain.pricing.ProviderMarkupPolicies;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ItineraryDeduplicatorTest {

    private final ItineraryDeduplicator deduplicator = new ItineraryDeduplicator();
    private final ProviderMarkupPolicies fivePercentMarkups = TestProviderMarkups.fivePercentForEveryProvider();

    @Test
    void keepsTheCheapestItineraryWhenTwoProvidersReturnTheSameFlight() {
        // given
        PricedItinerary alphaOffer = fivePercentMarkups.price(TestItineraries.madridToAmsterdamViaParis(ProviderName.ALPHA, "150.00"));
        PricedItinerary betaOffer = fivePercentMarkups.price(TestItineraries.madridToAmsterdamViaParis(ProviderName.BETA, "120.50"));
        PricedItinerary gammaOffer = fivePercentMarkups.price(TestItineraries.madridToAmsterdamViaParis(ProviderName.GAMMA, "130.00"));

        // when
        List<PricedItinerary> uniqueItineraries = deduplicator.keepCheapestPerDedupKey(List.of(alphaOffer, betaOffer, gammaOffer));

        // then
        assertThat(uniqueItineraries).containsExactly(betaOffer);
    }

    @Test
    void keepsTheCheapestFinalPriceEvenWhenItsBasePriceIsHigher() {
        // given
        ProviderMarkupPolicies markupsAlphaTen = TestProviderMarkups.withPercentages("10", "5", "5");
        PricedItinerary alphaOffer = markupsAlphaTen.price(TestItineraries.directMadridToParis(ProviderName.ALPHA, "100.00"));
        PricedItinerary betaOffer = markupsAlphaTen.price(TestItineraries.directMadridToParis(ProviderName.BETA, "102.00"));

        // when
        List<PricedItinerary> uniqueItineraries = deduplicator.keepCheapestPerDedupKey(List.of(alphaOffer, betaOffer));

        // then
        assertThat(uniqueItineraries).containsExactly(betaOffer);
        assertThat(uniqueItineraries.get(0).finalPrice().amount()).isEqualTo(new BigDecimal("107.10"));
    }

    @Test
    void keepsDifferentJourneysSeparately() {
        // given
        PricedItinerary withConnection = fivePercentMarkups.price(TestItineraries.madridToAmsterdamViaParis(ProviderName.ALPHA, "150.00"));
        PricedItinerary direct = fivePercentMarkups.price(TestItineraries.directMadridToParis(ProviderName.ALPHA, "90.00"));

        // when
        List<PricedItinerary> uniqueItineraries = deduplicator.keepCheapestPerDedupKey(List.of(withConnection, direct));

        // then
        assertThat(uniqueItineraries).containsExactly(withConnection, direct);
    }

    @Test
    void keepsTheFirstOfferWhenTwoProvidersTieOnFinalPrice() {
        // given
        Itinerary alphaItinerary = TestItineraries.directMadridToParis(ProviderName.ALPHA, "90.00");
        Itinerary betaItinerary = TestItineraries.directMadridToParis(ProviderName.BETA, "90.00");
        PricedItinerary alphaOffer = fivePercentMarkups.price(alphaItinerary);
        PricedItinerary betaOffer = fivePercentMarkups.price(betaItinerary);

        // when
        List<PricedItinerary> uniqueItineraries = deduplicator.keepCheapestPerDedupKey(List.of(alphaOffer, betaOffer));

        // then
        assertThat(uniqueItineraries).containsExactly(alphaOffer);
    }
}
