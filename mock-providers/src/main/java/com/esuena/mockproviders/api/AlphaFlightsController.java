package com.esuena.mockproviders.api;

import com.esuena.mockproviders.application.ProviderResponseSimulator;
import com.esuena.mockproviders.domain.ProviderName;
import com.esuena.mockproviders.domain.catalog.ProviderItinerary;
import com.esuena.mockproviders.infrastructure.format.AlphaJsonCatalogFormatter;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.util.List;

@RestController
public class AlphaFlightsController {

    private final ProviderResponseSimulator providerResponseSimulator;
    private final AlphaJsonCatalogFormatter catalogFormatter;

    public AlphaFlightsController(
            ProviderResponseSimulator providerResponseSimulator, AlphaJsonCatalogFormatter catalogFormatter) {
        this.providerResponseSimulator = providerResponseSimulator;
        this.catalogFormatter = catalogFormatter;
    }

    @GetMapping("/alpha/flights")
    public ResponseEntity<StreamingResponseBody> searchFlights() {
        List<ProviderItinerary> itineraries = providerResponseSimulator.respondToFlightSearch(ProviderName.ALPHA);
        StreamingResponseBody responseBody = new CatalogStreamingResponseBody(itineraries, catalogFormatter);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .body(responseBody);
    }
}
