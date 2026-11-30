package com.esuena.ingestion.api;

import com.esuena.ingestion.application.IngestionReport;
import com.esuena.ingestion.application.IngestionTrigger;
import com.esuena.ingestion.application.LatestIngestionReportStore;
import com.esuena.ingestion.application.RunIngestionUseCase;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

@RestController
@RequestMapping("/api/ingestions")
public class IngestionController {

    private final RunIngestionUseCase runIngestionUseCase;
    private final LatestIngestionReportStore latestIngestionReportStore;

    public IngestionController(RunIngestionUseCase runIngestionUseCase, LatestIngestionReportStore latestIngestionReportStore) {
        this.runIngestionUseCase = runIngestionUseCase;
        this.latestIngestionReportStore = latestIngestionReportStore;
    }

    @PostMapping
    public IngestionReportResponse runIngestionNow() {
        IngestionReport report = runIngestionUseCase.runIngestion(IngestionTrigger.MANUAL);
        return IngestionReportResponse.from(report);
    }

    @GetMapping("/latest")
    public ResponseEntity<Object> latestIngestion() {
        Optional<IngestionReport> latestReport = latestIngestionReportStore.latest();
        if (latestReport.isEmpty()) {
            ProblemDetail noIngestionYet = ProblemDetail.forStatusAndDetail(
                    HttpStatus.NOT_FOUND, "No ingestion has finished since the service started");
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(noIngestionYet);
        }
        return ResponseEntity.ok(IngestionReportResponse.from(latestReport.get()));
    }
}
