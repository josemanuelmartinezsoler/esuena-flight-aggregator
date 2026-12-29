package com.esuena.ingestion.infrastructure.provider.beta;

import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.infrastructure.provider.MalformedProviderResponseException;
import com.esuena.ingestion.infrastructure.provider.ParsedItineraryAssertions;
import com.esuena.ingestion.infrastructure.provider.ProviderSampleResponses;
import org.junit.jupiter.api.Test;

import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BetaXmlResponseParserTest {

    private final BetaXmlResponseParser parser = new BetaXmlResponseParser();

    @Test
    void translatesTheDeeplyNestedXmlOfMockBetaIntoDomainItineraries() {
        // given
        InputStream responseBody = asStream(ProviderSampleResponses.BETA_XML);

        // when
        List<Itinerary> itineraries = parser.parse(responseBody);

        // then
        assertThat(itineraries).hasSize(1);
        ParsedItineraryAssertions.assertIsTheMadridToAmsterdamSample(itineraries.get(0), ProviderName.BETA);
    }

    @Test
    void skipsAnItineraryWithAnUnreadablePriceButKeepsTheRest() {
        // given
        String brokenCopy = ProviderSampleResponses.BETA_XML
                .replace("<Itinerary id=\"BETA-000001\">", "<Itinerary id=\"BETA-000000\">")
                .replace("<Amount>123.45</Amount>", "<Amount>one hundred twenty</Amount>");
        String brokenItinerary = extractItineraryElement(brokenCopy);
        String xmlWithOneBrokenItinerary = ProviderSampleResponses.BETA_XML
                .replace("<Itineraries count=\"1\">", "<Itineraries count=\"2\">" + brokenItinerary);

        // when
        List<Itinerary> itineraries = parser.parse(asStream(xmlWithOneBrokenItinerary));

        // then
        assertThat(itineraries).hasSize(1);
        ParsedItineraryAssertions.assertIsTheMadridToAmsterdamSample(itineraries.get(0), ProviderName.BETA);
    }

    @Test
    void failsTheWholeResponseWhenTheXmlIsCutInTheMiddle() {
        // given
        String truncatedXml = ProviderSampleResponses.BETA_XML.substring(0, 200);

        // when / then
        assertThatThrownBy(() -> parser.parse(asStream(truncatedXml)))
                .isInstanceOf(MalformedProviderResponseException.class);
    }

    @Test
    void neverReadsALocalFileThroughAnExternalEntity(@TempDir Path temporaryFolder) throws IOException {
        // given: a response that tries to pull a local file into the currency (XXE)
        Path secretFile = temporaryFolder.resolve("secret.txt");
        Files.writeString(secretFile, "TOP-SECRET");
        String xxeDoctype = "<!DOCTYPE SearchResponse [<!ENTITY secret SYSTEM \"" + secretFile.toUri() + "\">]>";
        String hostileXml = ProviderSampleResponses.BETA_XML
                .replaceFirst("<SearchResponse", xxeDoctype + "<SearchResponse")
                .replace("<Currency>EUR</Currency>", "<Currency>&secret;</Currency>");

        // when / then: the response is rejected and the file content never reaches an itinerary
        assertThatThrownBy(() -> parser.parse(asStream(hostileXml)))
                .isInstanceOf(MalformedProviderResponseException.class)
                .hasMessageNotContaining("TOP-SECRET");
    }

    private static String extractItineraryElement(String xml) {
        int start = xml.indexOf("<Itinerary ");
        int end = xml.indexOf("</Itinerary>") + "</Itinerary>".length();
        return xml.substring(start, end);
    }

    private static InputStream asStream(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }
}
