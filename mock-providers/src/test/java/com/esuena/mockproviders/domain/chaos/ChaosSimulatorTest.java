package com.esuena.mockproviders.domain.chaos;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ChaosSimulatorTest {

    private static final int NUMBER_OF_CALLS = 10_000;

    @Test
    void neverFailsWhenTheErrorRateIsZero() {
        // given
        ChaosSimulator simulator = new ChaosSimulator(new ChaosSettings(100, 5000, 0.0), new Random(1));

        // when
        int failures = countFailures(simulator);

        // then
        assertThat(failures).isZero();
    }

    @Test
    void alwaysFailsWhenTheErrorRateIsOne() {
        // given
        ChaosSimulator simulator = new ChaosSimulator(new ChaosSettings(100, 5000, 1.0), new Random(2));

        // when
        int failures = countFailures(simulator);

        // then
        assertThat(failures).isEqualTo(NUMBER_OF_CALLS);
    }

    @Test
    void failsRoughlyAsOftenAsTheConfiguredErrorRate() {
        // given
        ChaosSimulator simulator = new ChaosSimulator(new ChaosSettings(100, 5000, 0.15), new Random(3));

        // when
        int failures = countFailures(simulator);

        // then
        assertThat(failures).isBetween(1_300, 1_700);
    }

    @Test
    void keepsEveryLatencyInsideTheConfiguredRangeAndReachesBothEnds() {
        // given
        ChaosSimulator simulator = new ChaosSimulator(new ChaosSettings(100, 110, 0.0), new Random(4));
        Duration shortestLatencySeen = Duration.ofDays(1);
        Duration longestLatencySeen = Duration.ZERO;

        // when
        for (int call = 0; call < NUMBER_OF_CALLS; call++) {
            Duration latency = simulator.decideNextCall().latency();
            if (latency.compareTo(shortestLatencySeen) < 0) {
                shortestLatencySeen = latency;
            }
            if (latency.compareTo(longestLatencySeen) > 0) {
                longestLatencySeen = latency;
            }
        }

        // then
        assertThat(shortestLatencySeen).isEqualTo(Duration.ofMillis(100));
        assertThat(longestLatencySeen).isEqualTo(Duration.ofMillis(110));
    }

    @Test
    void usesExactlyTheConfiguredLatencyWhenMinimumAndMaximumAreEqual() {
        // given
        ChaosSimulator simulator = new ChaosSimulator(new ChaosSettings(750, 750, 0.0), new Random(5));

        // when
        ChaosDecision decision = simulator.decideNextCall();

        // then
        assertThat(decision.latency()).isEqualTo(Duration.ofMillis(750));
    }

    @Test
    void givesTheSameDecisionsWhenTheRandomHasTheSameSeed() {
        // given
        ChaosSettings settings = new ChaosSettings(100, 5000, 0.15);
        ChaosSimulator firstSimulator = new ChaosSimulator(settings, new Random(6));
        ChaosSimulator secondSimulator = new ChaosSimulator(settings, new Random(6));

        // when / then
        for (int call = 0; call < 100; call++) {
            assertThat(secondSimulator.decideNextCall()).isEqualTo(firstSimulator.decideNextCall());
        }
    }

    @Test
    void rejectsSettingsWhereTheMinimumLatencyIsGreaterThanTheMaximum() {
        // when / then
        assertThatThrownBy(() -> new ChaosSettings(5000, 100, 0.15))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsAnErrorRateOutsideZeroToOne() {
        // when / then
        assertThatThrownBy(() -> new ChaosSettings(100, 5000, 1.5))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ChaosSettings(100, 5000, -0.1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static int countFailures(ChaosSimulator simulator) {
        int failures = 0;
        for (int call = 0; call < NUMBER_OF_CALLS; call++) {
            if (simulator.decideNextCall().shouldFail()) {
                failures++;
            }
        }
        return failures;
    }
}
