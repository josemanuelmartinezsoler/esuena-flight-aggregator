package com.esuena.ingestion.infrastructure.config;

import com.esuena.ingestion.infrastructure.messaging.JdbcIngestionEventPublisher;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
public class MessagingConfiguration {

    @Bean
    JdbcIngestionEventPublisher ingestionEventPublisher(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        return new JdbcIngestionEventPublisher(jdbcTemplate, objectMapper);
    }
}
