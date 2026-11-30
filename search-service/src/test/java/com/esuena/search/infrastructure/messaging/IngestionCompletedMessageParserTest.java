package com.esuena.search.infrastructure.messaging;

import com.esuena.search.domain.status.IngestionOutcome;
import com.esuena.search.domain.status.ProviderFetchStatus;
import com.esuena.search.domain.status.ProviderStatusSnapshot;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IngestionCompletedMessageParserTest {

    static final String MESSAGE_FROM_THE_INGESTION_SERVICE = """
            {"eventType":"IngestionCompleted","ingestionId":"6f1c","startedAt":"2026-11-27T10:00:00Z",
             "finishedAt":"2026-11-27T10:00:03.2Z","outcome":"PARTIAL","itinerariesReceived":4000,
             "itinerariesRejected":320,"uniqueItineraries":3100,"itinerariesStored":3100,
             "providers":[{"provider":"ALPHA","status":"OK","itineraryCount":2000,"durationMs":1830,"failureDetail":null},
                          {"provider":"BETA","status":"TIMEOUT","itineraryCount":0,"durationMs":3002,"failureDetail":"No answer in 3000 ms"}]}
            """;

    private final IngestionCompletedMessageParser parser = new IngestionCompletedMessageParser(new ObjectMapper());

    @Test
    void readsTheMessageExactlyAsTheIngestionServicePublishesIt() {
        // when
        ProviderStatusSnapshot snapshot = parser.parse(MESSAGE_FROM_THE_INGESTION_SERVICE);

        // then
        assertThat(snapshot.ingestionId()).isEqualTo("6f1c");
        assertThat(snapshot.finishedAt()).isEqualTo(Instant.parse("2026-11-27T10:00:03.2Z"));
        assertThat(snapshot.outcome()).isEqualTo(IngestionOutcome.PARTIAL);
        assertThat(snapshot.itinerariesStored()).isEqualTo(3100);
        assertThat(snapshot.providers()).hasSize(2);
        assertThat(snapshot.providers().get(1).provider()).isEqualTo("BETA");
        assertThat(snapshot.providers().get(1).status()).isEqualTo(ProviderFetchStatus.TIMEOUT);
        assertThat(snapshot.providers().get(1).failureDetail()).isEqualTo("No answer in 3000 ms");
    }

    @Test
    void toleratesNewFieldsAndUnknownStatusesFromAFutureIngestionService() {
        // given
        String futureMessage = """
                {"ingestionId":"7a2d","startedAt":"2026-11-27T10:05:00Z","finishedAt":"2026-11-27T10:05:02Z",
                 "outcome":"SOMETHING_NEW","itinerariesReceived":1,"itinerariesRejected":0,"uniqueItineraries":1,
                 "itinerariesStored":1,"aNewField":"ignored",
                 "providers":[{"provider":"DELTA","status":"THROTTLED","itineraryCount":1,"durationMs":5}]}
                """;

        // when
        ProviderStatusSnapshot snapshot = parser.parse(futureMessage);

        // then
        assertThat(snapshot.outcome()).isEqualTo(IngestionOutcome.UNKNOWN);
        assertThat(snapshot.providers().get(0).provider()).isEqualTo("DELTA");
        assertThat(snapshot.providers().get(0).status()).isEqualTo(ProviderFetchStatus.UNKNOWN);
    }

    @Test
    void rejectsAPayloadThatIsNotJson() {
        // when / then
        assertThatThrownBy(() -> parser.parse("this is not JSON"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsAMessageWithoutItsMandatoryFields() {
        // when / then
        assertThatThrownBy(() -> parser.parse("{\"outcome\":\"COMPLETE\"}"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
