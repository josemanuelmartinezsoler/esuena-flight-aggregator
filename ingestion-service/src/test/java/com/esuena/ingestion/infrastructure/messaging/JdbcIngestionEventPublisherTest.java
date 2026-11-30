package com.esuena.ingestion.infrastructure.messaging;

import com.esuena.ingestion.domain.ingestion.IngestionCompleted;
import com.esuena.ingestion.domain.ingestion.IngestionOutcome;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.domain.provider.ProviderFetchResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JdbcIngestionEventPublisherTest {

    @Test
    void doesNotBreakTheIngestionWhenTheDatabaseIsDown() {
        // given
        JdbcTemplate brokenJdbcTemplate = mock(JdbcTemplate.class);
        when(brokenJdbcTemplate.update(anyString(), org.mockito.ArgumentMatchers.<Object[]>any()))
                .thenThrow(new DataAccessResourceFailureException("database down"));
        JdbcIngestionEventPublisher publisher = new JdbcIngestionEventPublisher(brokenJdbcTemplate, new ObjectMapper());
        IngestionCompleted event = new IngestionCompleted("ingestion-1", Instant.now(), Instant.now(),
                IngestionOutcome.COMPLETE,
                List.of(ProviderFetchResult.succeeded(ProviderName.ALPHA, 10, Duration.ofMillis(120))),
                10, 0, 10, 10);

        // when / then
        assertThatCode(() -> publisher.publish(event)).doesNotThrowAnyException();
    }
}
