package com.esuena.search.domain.status;

public enum IngestionOutcome {

    COMPLETE,

    PARTIAL,

    FAILED,

    UNKNOWN;

    public static IngestionOutcome fromContractValue(String contractValue) {
        for (IngestionOutcome outcome : values()) {
            if (outcome.name().equals(contractValue)) {
                return outcome;
            }
        }
        return UNKNOWN;
    }
}
