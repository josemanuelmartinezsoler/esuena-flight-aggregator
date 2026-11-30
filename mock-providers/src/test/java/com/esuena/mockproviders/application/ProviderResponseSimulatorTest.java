package com.esuena.mockproviders.application;

import com.esuena.mockproviders.application.port.LatencyWaiter;
import com.esuena.mockproviders.domain.ProviderName;
import com.esuena.mockproviders.domain.catalog.CatalogGenerationSettings;
import com.esuena.mockproviders.domain.catalog.ProviderCatalogGenerator;
import com.esuena.mockproviders.domain.catalog.ProviderCatalogs;
import com.esuena.mockproviders.domain.catalog.ProviderItinerary;
import com.esuena.mockproviders.domain.chaos.ChaosSettings;
import com.esuena.mockproviders.domain.chaos.ChaosSimulator;
import com.esuena.mockproviders.domain.chaos.ProviderChaosSimulators;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProviderResponseSimulatorTest {

    private ProviderCatalogs providerCatalogs;
    private RecordingLatencyWaiter recordingLatencyWaiter;
    private ProviderResponseSimulator providerResponseSimulator;

    @BeforeEach
    void setUp() {
        CatalogGenerationSettings settings = new CatalogGenerationSettings(5, 42L, LocalDate.of(2026, 11, 27));
        providerCatalogs = new ProviderCatalogGenerator(settings).generateAllCatalogs();
        recordingLatencyWaiter = new RecordingLatencyWaiter();

        Map<ProviderName, ChaosSimulator> simulatorByProvider = new EnumMap<>(ProviderName.class);
        simulatorByProvider.put(ProviderName.ALPHA, new ChaosSimulator(new ChaosSettings(250, 250, 0.0), new Random(1)));
        simulatorByProvider.put(ProviderName.BETA, new ChaosSimulator(new ChaosSettings(100, 100, 1.0), new Random(2)));
        simulatorByProvider.put(ProviderName.GAMMA, new ChaosSimulator(ChaosSettings.wellBehaved(), new Random(3)));

        providerResponseSimulator = new ProviderResponseSimulator(
                providerCatalogs, new ProviderChaosSimulators(simulatorByProvider), recordingLatencyWaiter);
    }

    @Test
    void waitsTheDecidedLatencyAndThenReturnsTheProviderCatalog() {
        // when
        List<ProviderItinerary> itineraries = providerResponseSimulator.respondToFlightSearch(ProviderName.ALPHA);

        // then
        assertThat(recordingLatencyWaiter.recordedWaits).containsExactly(Duration.ofMillis(250));
        assertThat(itineraries).isEqualTo(providerCatalogs.catalogOf(ProviderName.ALPHA));
    }

    @Test
    void waitsFirstAndThenFailsWhenTheChaosSimulatorDecidesToFail() {
        // when / then
        assertThatThrownBy(() -> providerResponseSimulator.respondToFlightSearch(ProviderName.BETA))
                .isInstanceOf(SimulatedProviderFailureException.class)
                .hasMessageContaining("BETA");
        assertThat(recordingLatencyWaiter.recordedWaits).containsExactly(Duration.ofMillis(100));
    }

    private static final class RecordingLatencyWaiter implements LatencyWaiter {

        private final List<Duration> recordedWaits = new ArrayList<>();

        @Override
        public void waitFor(Duration latency) {
            recordedWaits.add(latency);
        }
    }
}
