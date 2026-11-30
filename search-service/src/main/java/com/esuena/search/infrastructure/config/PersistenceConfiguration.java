package com.esuena.search.infrastructure.config;

import com.esuena.search.infrastructure.persistence.JdbcItinerarySearchRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

@Configuration
public class PersistenceConfiguration {

    @Bean
    JdbcItinerarySearchRepository itinerarySearchRepository(NamedParameterJdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        return new JdbcItinerarySearchRepository(jdbcTemplate, objectMapper);
    }
}
