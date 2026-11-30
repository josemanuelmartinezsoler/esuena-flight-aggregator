package com.esuena.ingestion.application;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

public final class LatestIngestionReportStore {

    private final AtomicReference<IngestionReport> latestReport = new AtomicReference<>();

    public void remember(IngestionReport report) {
        latestReport.set(report);
    }

    public Optional<IngestionReport> latest() {
        return Optional.ofNullable(latestReport.get());
    }
}
