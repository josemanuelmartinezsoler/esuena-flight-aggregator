package com.esuena.ingestion.domain.pricing;

import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.PricedItinerary;
import com.esuena.ingestion.domain.model.ProviderName;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;

public final class ProviderMarkupPolicies {

    private final EnumMap<ProviderName, MarkupPolicy> markupPolicyByProvider = new EnumMap<>(ProviderName.class);

    // Every provider needs a markup: a new GDS cannot be added without deciding its markup.
    public ProviderMarkupPolicies(Map<ProviderName, MarkupPolicy> configuredMarkupPolicies) {
        for (ProviderName provider : ProviderName.values()) {
            MarkupPolicy markupPolicy = configuredMarkupPolicies.get(provider);
            if (markupPolicy == null) {
                throw new IllegalArgumentException("No markup is configured for provider " + provider);
            }
            markupPolicyByProvider.put(provider, markupPolicy);
        }
    }

    public MarkupPolicy policyFor(ProviderName provider) {
        return markupPolicyByProvider.get(provider);
    }

    public PricedItinerary price(Itinerary itinerary) {
        return policyFor(itinerary.provider()).price(itinerary);
    }

    public Map<ProviderName, BigDecimal> markupPercentageByProvider() {
        Map<ProviderName, BigDecimal> markupPercentages = new EnumMap<>(ProviderName.class);
        for (ProviderName provider : ProviderName.values()) {
            markupPercentages.put(provider, policyFor(provider).markupPercentage());
        }
        return markupPercentages;
    }
}
