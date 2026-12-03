package com.esuena.ingestion.domain.port;

import com.esuena.ingestion.domain.model.PricedItinerary;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.domain.pricing.MarkupPolicy;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface ItineraryRepository {

    int saveKeepingCheapest(List<PricedItinerary> pricedItineraries);

    Optional<BigDecimal> appliedMarkupPercentage(ProviderName provider);

    int repriceFinalPrices(ProviderName provider, MarkupPolicy markupPolicy);

    void rememberAppliedMarkup(ProviderName provider, BigDecimal markupPercentage);
}
