package com.esuena.ingestion.infrastructure.pricing;

import com.esuena.ingestion.application.RepriceStoredItinerariesUseCase;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;

// Not caught on purpose: if repricing fails, startup fails and the container restarts,
// because serving rows with a mix of old and new markups is worse than being down for a moment.
public class StartupRepricingRunner implements ApplicationRunner {

    private final RepriceStoredItinerariesUseCase repriceStoredItinerariesUseCase;

    public StartupRepricingRunner(RepriceStoredItinerariesUseCase repriceStoredItinerariesUseCase) {
        this.repriceStoredItinerariesUseCase = repriceStoredItinerariesUseCase;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        repriceStoredItinerariesUseCase.repriceProvidersWhoseMarkupChanged();
    }
}
