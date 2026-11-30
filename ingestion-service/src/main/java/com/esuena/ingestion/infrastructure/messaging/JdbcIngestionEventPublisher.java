package com.esuena.ingestion.infrastructure.messaging;

import com.esuena.ingestion.domain.ingestion.IngestionCompleted;
import com.esuena.ingestion.domain.port.IngestionEventPublisher;
import com.esuena.ingestion.domain.provider.ProviderFetchResult;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;

// Publishes the "ingestion finished" report as a row in ingestion_run; search-service polls that table.
// Same database as the data, so no extra infrastructure and the report cannot get lost between systems.
// Publishing never fails the ingestion: the itineraries are already saved.
public final class JdbcIngestionEventPublisher implements IngestionEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(JdbcIngestionEventPublisher.class);

    private static final String EVENT_TYPE = "IngestionCompleted";

    private static final String INSERT_REPORT_SQL =
            "INSERT INTO ingestion_run (ingestion_id, report) VALUES (?, CAST(? AS jsonb))";

    // Keep only recent history so the table does not grow forever.
    private static final String DELETE_OLD_REPORTS_SQL =
            "DELETE FROM ingestion_run WHERE id <= (SELECT max(id) FROM ingestion_run) - ?";
    private static final int REPORTS_TO_KEEP = 1000;

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public JdbcIngestionEventPublisher(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void publish(IngestionCompleted ingestionCompleted) {
        try {
            String reportJson = objectMapper.writeValueAsString(toMessage(ingestionCompleted));
            jdbcTemplate.update(INSERT_REPORT_SQL, ingestionCompleted.ingestionId(), reportJson);
            jdbcTemplate.update(DELETE_OLD_REPORTS_SQL, REPORTS_TO_KEEP);
            log.info("Ingestion report {} published", ingestionCompleted.ingestionId());
        } catch (JsonProcessingException | RuntimeException publishFailure) {
            log.warn("Could not publish the report of ingestion {} (the data was saved): {}",
                    ingestionCompleted.ingestionId(), publishFailure.getMessage());
        }
    }

    private IngestionCompletedMessage toMessage(IngestionCompleted ingestionCompleted) {
        List<ProviderStatusMessage> providerMessages = new ArrayList<>();
        for (ProviderFetchResult providerResult : ingestionCompleted.providerResults()) {
            providerMessages.add(new ProviderStatusMessage(
                    providerResult.provider().name(),
                    providerResult.status().name(),
                    providerResult.itineraryCount(),
                    providerResult.duration().toMillis(),
                    providerResult.failureDetail()));
        }
        return new IngestionCompletedMessage(
                EVENT_TYPE,
                ingestionCompleted.ingestionId(),
                ingestionCompleted.startedAt().toString(),
                ingestionCompleted.finishedAt().toString(),
                ingestionCompleted.outcome().name(),
                ingestionCompleted.itinerariesReceived(),
                ingestionCompleted.itinerariesRejected(),
                ingestionCompleted.uniqueItineraries(),
                ingestionCompleted.itinerariesStored(),
                providerMessages);
    }
}
