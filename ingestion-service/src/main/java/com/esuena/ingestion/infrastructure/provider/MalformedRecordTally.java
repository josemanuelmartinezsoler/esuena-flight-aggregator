package com.esuena.ingestion.infrastructure.provider;

import com.esuena.ingestion.domain.model.ProviderName;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class MalformedRecordTally {

    private static final Logger log = LoggerFactory.getLogger(MalformedRecordTally.class);
    private static final int DETAILED_WARNINGS_LIMIT = 5;

    private final ProviderName provider;
    private int skippedRecords;

    public MalformedRecordTally(ProviderName provider) {
        this.provider = provider;
    }

    public void recordSkipped(String recordDescription, RuntimeException problem) {
        skippedRecords = skippedRecords + 1;
        if (skippedRecords <= DETAILED_WARNINGS_LIMIT) {
            log.warn("{}: record {} dropped because it is malformed: {}", provider, recordDescription, problem.getMessage());
        }
    }

    public void logTotalIfAny() {
        if (skippedRecords > 0) {
            log.warn("{}: {} malformed records dropped in total", provider, skippedRecords);
        }
    }

    public int skippedRecords() {
        return skippedRecords;
    }
}
