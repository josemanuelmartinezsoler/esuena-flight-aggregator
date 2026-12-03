package com.esuena.ingestion.domain;

import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.domain.pricing.MarkupPolicy;
import com.esuena.ingestion.domain.pricing.ProviderMarkupPolicies;

import java.math.BigDecimal;
import java.util.Map;

public final class TestProviderMarkups {

    private TestProviderMarkups() {
    }

    public static ProviderMarkupPolicies withPercentages(String alphaPercentage, String betaPercentage, String gammaPercentage) {
        return new ProviderMarkupPolicies(Map.of(
                ProviderName.ALPHA, new MarkupPolicy(new BigDecimal(alphaPercentage)),
                ProviderName.BETA, new MarkupPolicy(new BigDecimal(betaPercentage)),
                ProviderName.GAMMA, new MarkupPolicy(new BigDecimal(gammaPercentage))));
    }

    public static ProviderMarkupPolicies fivePercentForEveryProvider() {
        return withPercentages("5", "5", "5");
    }
}
