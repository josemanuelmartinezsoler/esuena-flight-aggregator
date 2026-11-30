package com.esuena.ingestion.infrastructure.resilience;

import com.esuena.ingestion.domain.provider.ProviderFetchException;
import com.esuena.ingestion.domain.provider.ProviderFetchStatus;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

class ResilientFlightProviderClientTest {

    private final ExecutorService virtualThreadExecutor = Executors.newVirtualThreadPerTaskExecutor();
    private final ResilientFlightProviderClientFactory factory = new ResilientFlightProviderClientFactory(
            TestResilienceSettings.withTimeLimit(Duration.ofMillis(200)), virtualThreadExecutor);

    @AfterEach
    void stopExecutor() {
        virtualThreadExecutor.shutdownNow();
    }

    @Test
    void retriesTwiceOnHttp500AndThenReportsFailed() {
        // given
        CountingProviderClient alwaysHttp500 = CountingProviderClient.alwaysFailingWithHttpStatus(500);
        ResilientFlightProviderClient resilientClient = factory.protect(alwaysHttp500);

        // when
        ProviderFetchException failure = fetchExpectingFailure(resilientClient);

        // then
        assertThat(failure.status()).isEqualTo(ProviderFetchStatus.FAILED);
        assertThat(alwaysHttp500.callCount()).isEqualTo(3);
    }

    @Test
    void doesNotRetryOtherHttpErrorsBecauseTheyWillNotFixThemselves() {
        // given
        CountingProviderClient alwaysHttp404 = CountingProviderClient.alwaysFailingWithHttpStatus(404);
        ResilientFlightProviderClient resilientClient = factory.protect(alwaysHttp404);

        // when
        ProviderFetchException failure = fetchExpectingFailure(resilientClient);

        // then
        assertThat(failure.status()).isEqualTo(ProviderFetchStatus.FAILED);
        assertThat(alwaysHttp404.callCount()).isEqualTo(1);
    }

    @Test
    void reportsTimeoutWithoutRetryingWhenTheProviderIsTooSlow() {
        // given
        CountingProviderClient slowProvider = CountingProviderClient.answeringAfter(Duration.ofSeconds(2));
        ResilientFlightProviderClient resilientClient = factory.protect(slowProvider);

        // when
        ProviderFetchException failure = fetchExpectingFailure(resilientClient);

        // then
        assertThat(failure.status()).isEqualTo(ProviderFetchStatus.TIMEOUT);
        assertThat(slowProvider.callCount()).isEqualTo(1);
    }

    @Test
    void opensTheCircuitAfterRepeatedFailuresAndStopsCallingTheProvider() {
        // given
        CountingProviderClient alwaysHttp500 = CountingProviderClient.alwaysFailingWithHttpStatus(500);
        ResilientFlightProviderClient resilientClient = factory.protect(alwaysHttp500);
        fetchExpectingFailure(resilientClient);
        fetchExpectingFailure(resilientClient);
        int callsBeforeCircuitOpened = alwaysHttp500.callCount();

        // when
        ProviderFetchException failure = fetchExpectingFailure(resilientClient);

        // then
        assertThat(resilientClient.circuitBreakerState()).isEqualTo(CircuitBreaker.State.OPEN);
        assertThat(failure.status()).isEqualTo(ProviderFetchStatus.CIRCUIT_OPEN);
        assertThat(alwaysHttp500.callCount()).isEqualTo(callsBeforeCircuitOpened);
    }

    private static ProviderFetchException fetchExpectingFailure(ResilientFlightProviderClient resilientClient) {
        return catchThrowableOfType(ProviderFetchException.class, resilientClient::fetchItineraries);
    }
}
