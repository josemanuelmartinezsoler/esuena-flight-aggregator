package com.esuena.mockproviders.api;

import com.esuena.mockproviders.application.ProviderResponseSimulator;
import com.esuena.mockproviders.domain.ProviderName;
import com.esuena.mockproviders.domain.catalog.ProviderItinerary;
import com.esuena.mockproviders.infrastructure.format.GammaCsvCatalogFormatter;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
public class GammaFlightsController {

    private static final MediaType PLAIN_TEXT_UTF8 = new MediaType("text", "plain", StandardCharsets.UTF_8);

    private final ProviderResponseSimulator providerResponseSimulator;
    private final GammaCsvCatalogFormatter catalogFormatter;

    public GammaFlightsController(
            ProviderResponseSimulator providerResponseSimulator, GammaCsvCatalogFormatter catalogFormatter) {
        this.providerResponseSimulator = providerResponseSimulator;
        this.catalogFormatter = catalogFormatter;
    }

    @GetMapping("/gamma/flights")
    public ResponseEntity<StreamingResponseBody> searchFlights() {
        List<ProviderItinerary> itineraries = providerResponseSimulator.respondToFlightSearch(ProviderName.GAMMA);
        StreamingResponseBody responseBody = new CatalogStreamingResponseBody(itineraries, catalogFormatter);
        return ResponseEntity.ok()
                .contentType(PLAIN_TEXT_UTF8)
                .body(responseBody);
    }
}
