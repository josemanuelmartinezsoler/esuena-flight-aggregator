package com.esuena.search.api;

import com.esuena.search.application.IngestionNotificationService;
import com.esuena.search.domain.status.ProviderStatusSnapshot;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

@RestController
@RequestMapping("/api/providers/status")
public class ProviderStatusController {

    private final IngestionNotificationService ingestionNotificationService;

    public ProviderStatusController(IngestionNotificationService ingestionNotificationService) {
        this.ingestionNotificationService = ingestionNotificationService;
    }

    @GetMapping
    public ProvidersStatusResponse latestProviderStatus() {
        Optional<ProviderStatusSnapshot> latestIngestion = ingestionNotificationService.latestKnownIngestion();
        if (latestIngestion.isEmpty()) {
            return new ProvidersStatusResponse(null);
        }
        return new ProvidersStatusResponse(IngestionSummaryResponse.from(latestIngestion.get()));
    }
}
