package com.esuena.mockproviders.infrastructure.format;

import com.esuena.mockproviders.domain.catalog.ProviderItinerary;

import java.io.IOException;
import java.io.OutputStream;
import java.util.List;

public interface CatalogFormatter {

    void writeCatalog(List<ProviderItinerary> itineraries, OutputStream outputStream) throws IOException;
}
