package com.esuena.ingestion.infrastructure.provider;

import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.domain.provider.ProviderFetchException;
import com.esuena.ingestion.domain.provider.ProviderFetchStatus;

public class ProviderHttpStatusException extends ProviderFetchException {

    private final int httpStatusCode;

    public ProviderHttpStatusException(ProviderName provider, int httpStatusCode) {
        super(provider, ProviderFetchStatus.FAILED, "HTTP " + httpStatusCode);
        this.httpStatusCode = httpStatusCode;
    }

    public int httpStatusCode() {
        return httpStatusCode;
    }
}
