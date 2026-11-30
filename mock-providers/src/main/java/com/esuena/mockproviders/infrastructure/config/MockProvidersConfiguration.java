package com.esuena.mockproviders.infrastructure.config;

import com.esuena.mockproviders.application.ProviderResponseSimulator;
import com.esuena.mockproviders.application.port.LatencyWaiter;
import com.esuena.mockproviders.domain.ProviderName;
import com.esuena.mockproviders.domain.catalog.CatalogGenerationSettings;
import com.esuena.mockproviders.domain.catalog.ProviderCatalogGenerator;
import com.esuena.mockproviders.domain.catalog.ProviderCatalogs;
import com.esuena.mockproviders.domain.chaos.ChaosSettings;
import com.esuena.mockproviders.domain.chaos.ChaosSimulator;
import com.esuena.mockproviders.domain.chaos.ProviderChaosSimulators;
import com.esuena.mockproviders.infrastructure.chaos.ThreadSleepLatencyWaiter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

@Configuration
public class MockProvidersConfiguration {

    private static final Logger log = LoggerFactory.getLogger(MockProvidersConfiguration.class);

    @Bean
    public Clock systemClock() {
        return Clock.systemUTC();
    }

    @Bean
    public ProviderCatalogs providerCatalogs(MockProvidersProperties properties, Clock systemClock) {
        CatalogGenerationSettings settings = new CatalogGenerationSettings(
                properties.itinerariesPerProvider(), properties.catalogSeed(), LocalDate.now(systemClock));

        long startNanos = System.nanoTime();
        ProviderCatalogs catalogs = new ProviderCatalogGenerator(settings).generateAllCatalogs();
        long elapsedMillis = (System.nanoTime() - startNanos) / 1_000_000;

        log.info("Catalog generated: {} itineraries per provider ({} in total), seed {}, date {}, in {} ms",
                settings.itinerariesPerProvider(), catalogs.totalItineraryCount(),
                settings.seed(), settings.referenceDate(), elapsedMillis);
        return catalogs;
    }

    @Bean
    public ProviderChaosSimulators providerChaosSimulators(MockProvidersProperties properties) {
        Map<ProviderName, ChaosSimulator> simulatorByProvider = new EnumMap<>(ProviderName.class);
        simulatorByProvider.put(ProviderName.ALPHA, createChaosSimulator(ProviderName.ALPHA, properties.alpha()));
        simulatorByProvider.put(ProviderName.BETA, createChaosSimulator(ProviderName.BETA, properties.beta()));
        simulatorByProvider.put(ProviderName.GAMMA, createChaosSimulator(ProviderName.GAMMA, properties.gamma()));
        return new ProviderChaosSimulators(simulatorByProvider);
    }

    @Bean
    public LatencyWaiter latencyWaiter() {
        return new ThreadSleepLatencyWaiter();
    }

    @Bean
    public ProviderResponseSimulator providerResponseSimulator(
            ProviderCatalogs providerCatalogs,
            ProviderChaosSimulators providerChaosSimulators,
            LatencyWaiter latencyWaiter) {
        return new ProviderResponseSimulator(providerCatalogs, providerChaosSimulators, latencyWaiter);
    }

    private static ChaosSimulator createChaosSimulator(ProviderName provider, ProviderChaosProperties chaosProperties) {
        ChaosSettings settings = chaosProperties.toChaosSettings();
        log.info("Chaos for {}: latency {}-{} ms, error rate {}",
                provider, settings.minimumLatencyMillis(), settings.maximumLatencyMillis(), settings.errorRate());
        return new ChaosSimulator(settings, new Random());
    }
}
