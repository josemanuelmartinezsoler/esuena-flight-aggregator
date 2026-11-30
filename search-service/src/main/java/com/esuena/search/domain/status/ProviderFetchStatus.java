package com.esuena.search.domain.status;

public enum ProviderFetchStatus {

    OK,

    FAILED,

    TIMEOUT,

    CIRCUIT_OPEN,

    UNKNOWN;

    public static ProviderFetchStatus fromContractValue(String contractValue) {
        for (ProviderFetchStatus status : values()) {
            if (status.name().equals(contractValue)) {
                return status;
            }
        }
        return UNKNOWN;
    }
}
