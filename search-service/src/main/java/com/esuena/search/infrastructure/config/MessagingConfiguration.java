package com.esuena.search.infrastructure.config;

import com.esuena.search.application.IngestionNotificationService;
import com.esuena.search.infrastructure.messaging.JdbcIngestionEventPoller;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
public class MessagingConfiguration {

    @Bean(initMethod = "start", destroyMethod = "stop")
    JdbcIngestionEventPoller ingestionEventPoller(
            JdbcTemplate jdbcTemplate,
            ObjectMapper objectMapper,
            IngestionNotificationService notificationService,
            SearchProperties properties) {
        return new JdbcIngestionEventPoller(
                jdbcTemplate,
                objectMapper,
                notificationService,
                properties.events().pollInterval(),
                properties.events().maximumEntriesPerPoll());
    }
}
