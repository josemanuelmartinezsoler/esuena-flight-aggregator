package com.esuena.ingestion.infrastructure.config;

import com.esuena.ingestion.application.RunIngestionUseCase;
import com.esuena.ingestion.infrastructure.scheduling.ScheduledIngestionTrigger;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "ingestion.schedule", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfiguration {

    @Bean
    ScheduledIngestionTrigger scheduledIngestionTrigger(RunIngestionUseCase runIngestionUseCase) {
        return new ScheduledIngestionTrigger(runIngestionUseCase);
    }
}
