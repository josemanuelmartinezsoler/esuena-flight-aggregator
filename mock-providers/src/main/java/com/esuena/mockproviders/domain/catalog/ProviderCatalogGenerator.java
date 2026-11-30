package com.esuena.mockproviders.domain.catalog;

import com.esuena.mockproviders.domain.ProviderName;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class ProviderCatalogGenerator {

    private static final double SHARED_FLIGHT_PROBABILITY = 0.5;

    private static final double LOWEST_PROVIDER_PRICE_FACTOR = 0.85;
    private static final double PROVIDER_PRICE_FACTOR_SPREAD = 0.35;

    private static final long PROVIDER_SEED_SPACING = 1_000_003L;

    private final CatalogGenerationSettings settings;
    private final FlightPlanFactory flightPlanFactory;

    public ProviderCatalogGenerator(CatalogGenerationSettings settings) {
        this.settings = settings;
        this.flightPlanFactory = new FlightPlanFactory(settings.referenceDate(), new ConnectionScenarioPicker());
    }

    public ProviderCatalogs generateAllCatalogs() {
        List<FlightPlan> sharedFlightPlans = generateSharedFlightPlans();

        Map<ProviderName, List<ProviderItinerary>> itinerariesByProvider = new EnumMap<>(ProviderName.class);
        for (ProviderName provider : ProviderName.values()) {
            List<ProviderItinerary> providerCatalog = generateCatalogForProvider(provider, sharedFlightPlans);
            itinerariesByProvider.put(provider, providerCatalog);
        }
        return new ProviderCatalogs(itinerariesByProvider);
    }

    private List<FlightPlan> generateSharedFlightPlans() {
        Random sharedRandom = new Random(settings.seed());
        List<FlightPlan> sharedFlightPlans = new ArrayList<>();
        for (int position = 0; position < settings.itinerariesPerProvider(); position++) {
            sharedFlightPlans.add(flightPlanFactory.createFlightPlan(sharedRandom));
        }
        return sharedFlightPlans;
    }

    private List<ProviderItinerary> generateCatalogForProvider(ProviderName provider, List<FlightPlan> sharedFlightPlans) {
        Random providerRandom = new Random(seedForProvider(provider));
        List<ProviderItinerary> providerCatalog = new ArrayList<>();

        for (int position = 0; position < settings.itinerariesPerProvider(); position++) {
            FlightPlan flightPlan = pickSharedOrExclusiveFlightPlan(sharedFlightPlans.get(position), providerRandom);
            BigDecimal providerPrice = applyProviderPriceVariation(flightPlan.baseFare(), providerRandom);
            providerCatalog.add(new ProviderItinerary(
                    buildProviderItineraryId(provider, position),
                    provider,
                    flightPlan.carrierCode(),
                    providerPrice,
                    EuropeanTravelReferenceData.CURRENCY,
                    flightPlan.segments()));
        }
        return providerCatalog;
    }

    private FlightPlan pickSharedOrExclusiveFlightPlan(FlightPlan sharedFlightPlan, Random providerRandom) {
        boolean resellSharedFlight = providerRandom.nextDouble() < SHARED_FLIGHT_PROBABILITY;
        if (resellSharedFlight) {
            return sharedFlightPlan;
        }
        return flightPlanFactory.createFlightPlan(providerRandom);
    }

    private BigDecimal applyProviderPriceVariation(BigDecimal baseFare, Random providerRandom) {
        double priceFactor = LOWEST_PROVIDER_PRICE_FACTOR + providerRandom.nextDouble() * PROVIDER_PRICE_FACTOR_SPREAD;
        return baseFare.multiply(BigDecimal.valueOf(priceFactor)).setScale(2, RoundingMode.HALF_UP);
    }

    private long seedForProvider(ProviderName provider) {
        return settings.seed() + PROVIDER_SEED_SPACING * (provider.ordinal() + 1);
    }

    private static String buildProviderItineraryId(ProviderName provider, int position) {
        return String.format("%s-%06d", provider.itineraryIdPrefix(), position + 1);
    }
}
