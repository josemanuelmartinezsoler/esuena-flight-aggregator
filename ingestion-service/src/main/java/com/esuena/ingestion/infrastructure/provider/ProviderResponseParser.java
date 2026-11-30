package com.esuena.ingestion.infrastructure.provider;

import com.esuena.ingestion.domain.model.Itinerary;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

public interface ProviderResponseParser {

    List<Itinerary> parse(InputStream responseBody) throws IOException;
}
