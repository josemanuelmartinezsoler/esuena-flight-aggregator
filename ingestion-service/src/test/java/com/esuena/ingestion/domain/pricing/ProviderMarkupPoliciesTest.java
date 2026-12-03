package com.esuena.ingestion.domain.pricing;

import com.esuena.ingestion.domain.TestItineraries;
import com.esuena.ingestion.domain.TestProviderMarkups;
import com.esuena.ingestion.domain.model.PricedItinerary;
import com.esuena.ingestion.domain.model.ProviderName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProviderMarkupPoliciesTest {

    @Test
    void pricesEachItineraryWithItsOwnProviderMarkup() {
        // given
        ProviderMarkupPolicies markupPolicies = TestProviderMarkups.withPercentages("10", "5", "0");

        // when
        PricedItinerary alphaOffer = markupPolicies.price(TestItineraries.directMadridToParis(ProviderName.ALPHA, "100.00"));
        PricedItinerary gammaOffer = markupPolicies.price(TestItineraries.directMadridToParis(ProviderName.GAMMA, "100.00"));

        // then
        assertThat(alphaOffer.finalPrice().amount()).isEqualTo(new BigDecimal("110.00"));
        assertThat(gammaOffer.finalPrice().amount()).isEqualTo(new BigDecimal("100.00"));
    }

    @Test
    void refusesToStartWithoutAMarkupForEveryProvider() {
        // given
        Map<ProviderName, MarkupPolicy> withoutGamma = Map.of(
                ProviderName.ALPHA, new MarkupPolicy(new BigDecimal("5")),
                ProviderName.BETA, new MarkupPolicy(new BigDecimal("5")));

        // when / then
        assertThatThrownBy(() -> new ProviderMarkupPolicies(withoutGamma))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("GAMMA");
    }
}
