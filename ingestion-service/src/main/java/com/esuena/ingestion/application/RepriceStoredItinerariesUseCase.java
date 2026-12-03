package com.esuena.ingestion.application;

import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.domain.port.ItineraryRepository;
import com.esuena.ingestion.domain.pricing.MarkupPolicy;
import com.esuena.ingestion.domain.pricing.ProviderMarkupPolicies;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.util.Optional;

// Stored prices keep the markup they were computed with, because the upsert only writes cheaper offers.
// So when a provider's markup changes, its stored rows are repriced once, at startup.
public final class RepriceStoredItinerariesUseCase {

    private static final Logger log = LoggerFactory.getLogger(RepriceStoredItinerariesUseCase.class);

    private final IngestionLock ingestionLock;
    private final ItineraryRepository itineraryRepository;
    private final ProviderMarkupPolicies providerMarkupPolicies;

    public RepriceStoredItinerariesUseCase(
            IngestionLock ingestionLock,
            ItineraryRepository itineraryRepository,
            ProviderMarkupPolicies providerMarkupPolicies) {
        this.ingestionLock = ingestionLock;
        this.itineraryRepository = itineraryRepository;
        this.providerMarkupPolicies = providerMarkupPolicies;
    }

    // Waits for a running ingestion to finish, so the rows are not repriced while they are being written.
    public void repriceProvidersWhoseMarkupChanged() {
        ingestionLock.acquire();
        try {
            for (ProviderName provider : ProviderName.values()) {
                repriceProviderIfMarkupChanged(provider);
            }
        } finally {
            ingestionLock.release();
        }
    }

    private void repriceProviderIfMarkupChanged(ProviderName provider) {
        MarkupPolicy currentMarkupPolicy = providerMarkupPolicies.policyFor(provider);
        BigDecimal currentPercentage = currentMarkupPolicy.markupPercentage();
        Optional<BigDecimal> previousPercentage = itineraryRepository.appliedMarkupPercentage(provider);
        if (previousPercentage.isPresent() && previousPercentage.get().compareTo(currentPercentage) == 0) {
            return;
        }

        int repricedRows = itineraryRepository.repriceFinalPrices(provider, currentMarkupPolicy);
        itineraryRepository.rememberAppliedMarkup(provider, currentPercentage);
        log.info("Repriced {} {} itineraries: {} -> {}",
                repricedRows, provider, describePreviousPercentage(previousPercentage), percentText(currentPercentage));
    }

    private static String describePreviousPercentage(Optional<BigDecimal> previousPercentage) {
        if (previousPercentage.isEmpty()) {
            return "no markup recorded";
        }
        return percentText(previousPercentage.get());
    }

    private static String percentText(BigDecimal percentage) {
        return percentage.stripTrailingZeros().toPlainString() + "%";
    }
}
