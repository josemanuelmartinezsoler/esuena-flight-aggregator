package com.esuena.mockproviders.domain.catalog;

import java.util.random.RandomGenerator;

public final class ConnectionScenarioPicker {

    private static final double DEAD_LEG_PROBABILITY = 0.04;
    private static final double NEGATIVE_CONNECTION_PROBABILITY = 0.02;
    private static final double TOO_SHORT_CONNECTION_PROBABILITY = 0.02;
    private static final double TOO_LONG_CONNECTION_PROBABILITY = 0.02;

    public ConnectionScenario pickScenario(RandomGenerator random) {
        double diceRoll = random.nextDouble();

        double upperLimit = DEAD_LEG_PROBABILITY;
        if (diceRoll < upperLimit) {
            return ConnectionScenario.DEAD_LEG;
        }
        upperLimit = upperLimit + NEGATIVE_CONNECTION_PROBABILITY;
        if (diceRoll < upperLimit) {
            return ConnectionScenario.NEGATIVE_CONNECTION_TIME;
        }
        upperLimit = upperLimit + TOO_SHORT_CONNECTION_PROBABILITY;
        if (diceRoll < upperLimit) {
            return ConnectionScenario.TOO_SHORT_CONNECTION;
        }
        upperLimit = upperLimit + TOO_LONG_CONNECTION_PROBABILITY;
        if (diceRoll < upperLimit) {
            return ConnectionScenario.TOO_LONG_CONNECTION;
        }
        return ConnectionScenario.VALID_CONNECTION;
    }
}
