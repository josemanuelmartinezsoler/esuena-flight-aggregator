package com.esuena.ingestion.infrastructure.config;

import com.esuena.ingestion.infrastructure.persistence.JdbcItineraryRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
public class PersistenceConfiguration {

    @Bean
    JdbcItineraryRepository itineraryRepository(
            JdbcTemplate jdbcTemplate, ObjectMapper objectMapper, IngestionProperties properties) {
        return new JdbcItineraryRepository(jdbcTemplate, objectMapper, properties.persistence().batchSize());
    }
}
