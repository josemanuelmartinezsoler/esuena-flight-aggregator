package com.esuena.search.infrastructure.messaging;

import com.esuena.search.application.IngestionNotificationService;
import com.esuena.search.domain.status.ProviderStatusSnapshot;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

// Polls the ingestion_run table that ingestion-service writes: "is there a report newer than the last one I saw?".
// Plain polling, no broker: one cheap indexed query per second is enough for a dashboard, and every
// search instance sees every report (each keeps its own "last seen id").
public final class JdbcIngestionEventPoller {

    private static final Logger log = LoggerFactory.getLogger(JdbcIngestionEventPoller.class);

    private static final String LATEST_REPORT_SQL =
            "SELECT id, report::text AS report FROM ingestion_run ORDER BY id DESC LIMIT 1";
    private static final String NEWER_REPORTS_SQL =
            "SELECT id, report::text AS report FROM ingestion_run WHERE id > ? ORDER BY id LIMIT ?";

    private final JdbcTemplate jdbcTemplate;
    private final IngestionCompletedMessageParser messageParser;
    private final IngestionNotificationService notificationService;
    private final Duration pollInterval;
    private final int maximumReportsPerPoll;

    private ScheduledExecutorService pollingThread;
    // Only touched by the single polling thread, so no synchronization is needed.
    private boolean startingPointKnown = false;
    private long lastSeenReportId = 0;
    private boolean databaseWasUnavailable = false;

    public JdbcIngestionEventPoller(
            JdbcTemplate jdbcTemplate,
            ObjectMapper objectMapper,
            IngestionNotificationService notificationService,
            Duration pollInterval,
            int maximumReportsPerPoll) {
        this.jdbcTemplate = jdbcTemplate;
        this.messageParser = new IngestionCompletedMessageParser(objectMapper);
        this.notificationService = notificationService;
        this.pollInterval = pollInterval;
        this.maximumReportsPerPoll = maximumReportsPerPoll;
    }

    public void start() {
        ThreadFactory namedThread = Thread.ofPlatform().name("ingestion-reports-poller").daemon(true).factory();
        pollingThread = Executors.newSingleThreadScheduledExecutor(namedThread);
        // Fixed DELAY: the next poll starts after the previous one ends, so polls never overlap.
        pollingThread.scheduleWithFixedDelay(this::pollOnceWithoutEverThrowing,
                0, pollInterval.toMillis(), TimeUnit.MILLISECONDS);
        log.info("Polling ingestion_run every {}", pollInterval);
    }

    public void stop() {
        if (pollingThread != null) {
            pollingThread.shutdownNow();
        }
    }

    // A scheduled task that throws is never run again, so everything is caught here.
    void pollOnceWithoutEverThrowing() {
        try {
            if (!startingPointKnown) {
                findStartingPoint();
            }
            readNewReports();
            reportDatabaseIsBackIfItWasDown();
        } catch (Exception pollFailure) {
            reportDatabaseIsUnavailable(pollFailure);
        }
    }

    // At startup, remember the latest report (so the status panel is not empty) WITHOUT treating it as news.
    private void findStartingPoint() {
        List<StoredReport> latestReports = jdbcTemplate.query(LATEST_REPORT_SQL, JdbcIngestionEventPoller::toStoredReport);
        if (!latestReports.isEmpty()) {
            StoredReport latest = latestReports.get(0);
            lastSeenReportId = latest.id();
            rememberPastIngestion(latest);
        }
        startingPointKnown = true;
        log.info("ingestion_run: reading reports after id {}", lastSeenReportId);
    }

    private void readNewReports() {
        List<StoredReport> newReports = jdbcTemplate.query(
                NEWER_REPORTS_SQL, JdbcIngestionEventPoller::toStoredReport, lastSeenReportId, maximumReportsPerPoll);
        for (StoredReport newReport : newReports) {
            handleNewReport(newReport);
            // Always advance, even if the report was unreadable: a broken row must not block the next ones.
            lastSeenReportId = newReport.id();
        }
    }

    private void handleNewReport(StoredReport report) {
        try {
            ProviderStatusSnapshot completedIngestion = messageParser.parse(report.json());
            notificationService.onIngestionCompleted(completedIngestion);
        } catch (IllegalArgumentException unreadableReport) {
            log.warn("Report {} ignored: {}", report.id(), unreadableReport.getMessage());
        }
    }

    private void rememberPastIngestion(StoredReport report) {
        try {
            notificationService.rememberIngestionThatAlreadyHappened(messageParser.parse(report.json()));
        } catch (IllegalArgumentException unreadableReport) {
            log.warn("The latest report could not be read: {}", unreadableReport.getMessage());
        }
    }

    // One warning when it goes down and one when it comes back, not one error per second.
    private void reportDatabaseIsUnavailable(Exception pollFailure) {
        if (!databaseWasUnavailable) {
            log.warn("Cannot read ingestion_run, retrying every {}: {}", pollInterval, pollFailure.getMessage());
            databaseWasUnavailable = true;
        }
    }

    private void reportDatabaseIsBackIfItWasDown() {
        if (databaseWasUnavailable) {
            log.info("ingestion_run is readable again");
            databaseWasUnavailable = false;
        }
    }

    private static StoredReport toStoredReport(ResultSet row, int rowNumber) throws SQLException {
        return new StoredReport(row.getLong("id"), row.getString("report"));
    }

    private record StoredReport(long id, String json) {
    }
}
