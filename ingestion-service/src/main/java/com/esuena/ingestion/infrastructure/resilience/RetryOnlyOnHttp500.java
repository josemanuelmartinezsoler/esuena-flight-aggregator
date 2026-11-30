package com.esuena.ingestion.infrastructure.resilience;

import com.esuena.ingestion.infrastructure.provider.ProviderHttpStatusException;

import java.util.function.Predicate;

public final class RetryOnlyOnHttp500 implements Predicate<Throwable> {

    private static final int HTTP_INTERNAL_SERVER_ERROR = 500;

    @Override
    public boolean test(Throwable failure) {
        if (failure instanceof ProviderHttpStatusException httpStatusFailure) {
            return httpStatusFailure.httpStatusCode() == HTTP_INTERNAL_SERVER_ERROR;
        }
        return false;
    }
}
