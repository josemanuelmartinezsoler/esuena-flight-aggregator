package com.esuena.ingestion.infrastructure.scheduling;

import com.esuena.ingestion.application.IngestionAlreadyRunningException;
import com.esuena.ingestion.application.IngestionTrigger;
import com.esuena.ingestion.application.RunIngestionUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

public class ScheduledIngestionTrigger {

    private static final Logger log = LoggerFactory.getLogger(ScheduledIngestionTrigger.class);

    private final RunIngestionUseCase runIngestionUseCase;

    public ScheduledIngestionTrigger(RunIngestionUseCase runIngestionUseCase) {
        this.runIngestionUseCase = runIngestionUseCase;
    }

    @Scheduled(
            initialDelayString = "${ingestion.schedule.initial-delay}",
            fixedDelayString = "${ingestion.schedule.interval}")
    public void runScheduledIngestion() {
        try {
            runIngestionUseCase.runIngestion(IngestionTrigger.SCHEDULED);
        } catch (IngestionAlreadyRunningException alreadyRunning) {
            log.info("Scheduled ingestion skipped: one is already running (probably a manual one)");
        } catch (RuntimeException unexpectedFailure) {
            log.error("The scheduled ingestion failed; it will be retried on the next run", unexpectedFailure);
        }
    }
}
