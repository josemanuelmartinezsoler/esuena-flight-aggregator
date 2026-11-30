package com.esuena.ingestion.domain.provider;

import com.esuena.ingestion.domain.model.ProviderName;

import java.util.Objects;

public class ProviderFetchException extends RuntimeException {

    private final ProviderName provider;
    private final ProviderFetchStatus status;

    public ProviderFetchException(ProviderName provider, ProviderFetchStatus status, String message, Throwable cause) {
        super(message, cause);
        this.provider = Objects.requireNonNull(provider, "The provider is required");
        this.status = Objects.requireNonNull(status, "The status is required");
        if (status == ProviderFetchStatus.OK) {
            throw new IllegalArgumentException("A failure cannot have the OK status");
        }
    }

    public ProviderFetchException(ProviderName provider, ProviderFetchStatus status, String message) {
        this(provider, status, message, null);
    }

    public ProviderName provider() {
        return provider;
    }

    public ProviderFetchStatus status() {
        return status;
    }
}
