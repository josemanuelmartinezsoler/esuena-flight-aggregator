package com.esuena.ingestion.domain.ingestion;

import com.esuena.ingestion.domain.provider.ProviderFetchResult;

import java.util.List;

public enum IngestionOutcome {

    COMPLETE,

    PARTIAL,

    FAILED;

    public static IngestionOutcome fromProviderResults(List<ProviderFetchResult> providerResults) {
        int successfulProviders = 0;
        for (ProviderFetchResult providerResult : providerResults) {
            if (providerResult.isOk()) {
                successfulProviders = successfulProviders + 1;
            }
        }
        if (successfulProviders == 0) {
            return FAILED;
        }
        if (successfulProviders == providerResults.size()) {
            return COMPLETE;
        }
        return PARTIAL;
    }
}
