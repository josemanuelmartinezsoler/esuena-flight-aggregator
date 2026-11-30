package com.esuena.search.infrastructure.messaging;

import com.esuena.search.application.InMemorySearchCache;
import com.esuena.search.application.IngestionNotificationService;
import com.esuena.search.application.RecordingIngestionListener;
import com.esuena.search.domain.status.ProviderStatusSnapshot;
import com.esuena.search.testsupport.ItineraryTableFixture;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

@Testcontainers
class JdbcIngestionEventPollerIntegrationTest {

    @Container
    private static final PostgreSQLContainer<?> postgres = ItineraryTableFixture.newPostgresWithItinerarySchema();

    private final InMemorySearchCache searchCache = new InMemorySearchCache();
    private final RecordingIngestionListener listener = new RecordingIngestionListener();
    private final IngestionNotificationService notificationService =
            new IngestionNotificationService(searchCache, List.of(listener));

    private JdbcTemplate jdbcTemplate;
    private JdbcIngestionEventPoller poller;

    @BeforeEach
    void startWithAnEmptyTable() {
        jdbcTemplate = new JdbcTemplate(ItineraryTableFixture.dataSource(postgres));
        jdbcTemplate.update("TRUNCATE ingestion_run RESTART IDENTITY");
        poller = new JdbcIngestionEventPoller(jdbcTemplate, new ObjectMapper(), notificationService, Duration.ofSeconds(1), 50);
    }

    @Test
    void invalidatesTheCacheAndNotifiesWhenTheIngestionServicePublishesAReport() {
        // given
        poller.pollOnceWithoutEverThrowing();

        // when
        publishLikeTheIngestionService(IngestionCompletedMessageParserTest.MESSAGE_FROM_THE_INGESTION_SERVICE);
        poller.pollOnceWithoutEverThrowing();

        // then
        assertThat(searchCache.invalidations()).isEqualTo(1);
        assertThat(listener.receivedIngestions()).hasSize(1);
        assertThat(listener.receivedIngestions().get(0).ingestionId()).isEqualTo("6f1c");
        assertThat(notificationService.latestKnownIngestion()).isPresent();
    }

    @Test
    void readsEachReportOnlyOnce() {
        // given
        poller.pollOnceWithoutEverThrowing();
        publishLikeTheIngestionService(IngestionCompletedMessageParserTest.MESSAGE_FROM_THE_INGESTION_SERVICE);

        // when
        poller.pollOnceWithoutEverThrowing();
        poller.pollOnceWithoutEverThrowing();

        // then
        assertThat(listener.receivedIngestions()).hasSize(1);
    }

    @Test
    void remembersTheLastPastIngestionOnStartupWithoutTreatingItAsNew() {
        // given
        publishLikeTheIngestionService(IngestionCompletedMessageParserTest.MESSAGE_FROM_THE_INGESTION_SERVICE);

        // when
        poller.pollOnceWithoutEverThrowing();

        // then
        assertThat(notificationService.latestKnownIngestion()).isPresent();
        ProviderStatusSnapshot remembered = notificationService.latestKnownIngestion().get();
        assertThat(remembered.ingestionId()).isEqualTo("6f1c");
        assertThat(searchCache.invalidations()).isZero();
        assertThat(listener.receivedIngestions()).isEmpty();
    }

    @Test
    void skipsAnUnreadableReportAndKeepsReadingTheNextOnes() {
        // given
        poller.pollOnceWithoutEverThrowing();
        publishLikeTheIngestionService("\"this is valid JSON but not a report\"");
        publishLikeTheIngestionService(IngestionCompletedMessageParserTest.MESSAGE_FROM_THE_INGESTION_SERVICE);

        // when
        poller.pollOnceWithoutEverThrowing();

        // then
        assertThat(listener.receivedIngestions()).hasSize(1);
    }

    @Test
    void neverThrowsWhenTheDatabaseIsDown() {
        // given
        DriverManagerDataSource deadDatabase =
                new DriverManagerDataSource("jdbc:postgresql://localhost:1/nothing", "nobody", "nothing");
        JdbcIngestionEventPoller pollerWithoutDatabase = new JdbcIngestionEventPoller(
                new JdbcTemplate(deadDatabase), new ObjectMapper(), notificationService, Duration.ofSeconds(1), 50);

        // when / then
        assertThatCode(pollerWithoutDatabase::pollOnceWithoutEverThrowing).doesNotThrowAnyException();
    }

    private void publishLikeTheIngestionService(String reportJson) {
        jdbcTemplate.update("INSERT INTO ingestion_run (ingestion_id, report) VALUES ('test', CAST(? AS jsonb))", reportJson);
    }
}
