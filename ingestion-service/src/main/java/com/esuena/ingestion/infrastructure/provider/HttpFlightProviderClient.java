package com.esuena.ingestion.infrastructure.provider;

import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.domain.port.FlightProviderClient;
import com.esuena.ingestion.domain.provider.ProviderFetchException;
import com.esuena.ingestion.domain.provider.ProviderFetchStatus;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

public final class HttpFlightProviderClient implements FlightProviderClient {

    private static final int HTTP_OK = 200;

    private final ProviderName provider;
    private final URI catalogUri;
    private final HttpClient httpClient;
    private final ProviderResponseParser responseParser;
    private final Duration requestTimeout;

    public HttpFlightProviderClient(
            ProviderName provider,
            URI catalogUri,
            HttpClient httpClient,
            ProviderResponseParser responseParser,
            Duration requestTimeout) {
        this.provider = provider;
        this.catalogUri = catalogUri;
        this.httpClient = httpClient;
        this.responseParser = responseParser;
        this.requestTimeout = requestTimeout;
    }

    @Override
    public ProviderName providerName() {
        return provider;
    }

    @Override
    public List<Itinerary> fetchItineraries() {
        try {
            HttpResponse<InputStream> response = httpClient.send(buildCatalogRequest(), HttpResponse.BodyHandlers.ofInputStream());
            return readCatalog(response);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new ProviderFetchException(provider, ProviderFetchStatus.TIMEOUT, "Llamada interrumpida", interrupted);
        } catch (IOException networkProblem) {
            throw new ProviderFetchException(provider, ProviderFetchStatus.FAILED,
                    "Network error: " + describe(networkProblem), networkProblem);
        } catch (MalformedProviderResponseException unreadableResponse) {
            throw new ProviderFetchException(provider, ProviderFetchStatus.FAILED,
                    "Respuesta ilegible: " + unreadableResponse.getMessage(), unreadableResponse);
        }
    }

    private HttpRequest buildCatalogRequest() {
        return HttpRequest.newBuilder(catalogUri)
                .GET()
                .timeout(requestTimeout)
                .build();
    }

    private List<Itinerary> readCatalog(HttpResponse<InputStream> response) throws IOException {
        try (InputStream responseBody = response.body()) {
            if (response.statusCode() != HTTP_OK) {
                throw new ProviderHttpStatusException(provider, response.statusCode());
            }
            return responseParser.parse(responseBody);
        }
    }

    private static String describe(IOException networkProblem) {
        if (networkProblem.getMessage() == null) {
            return networkProblem.getClass().getSimpleName();
        }
        return networkProblem.getMessage();
    }
}
