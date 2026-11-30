package com.esuena.mockproviders.api;

import com.esuena.mockproviders.domain.catalog.ProviderItinerary;
import com.esuena.mockproviders.infrastructure.format.CatalogFormatter;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.IOException;
import java.io.OutputStream;
import java.util.List;

final class CatalogStreamingResponseBody implements StreamingResponseBody {

    private final List<ProviderItinerary> itineraries;
    private final CatalogFormatter catalogFormatter;

    CatalogStreamingResponseBody(List<ProviderItinerary> itineraries, CatalogFormatter catalogFormatter) {
        this.itineraries = itineraries;
        this.catalogFormatter = catalogFormatter;
    }

    @Override
    public void writeTo(OutputStream outputStream) throws IOException {
        catalogFormatter.writeCatalog(itineraries, outputStream);
    }
}
