package com.esuena.mockproviders.infrastructure.format;

import com.esuena.mockproviders.domain.ProviderName;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BetaXmlCatalogFormatterTest {

    @Test
    void writesDeeplyNestedXmlWithPricingAndSegments() throws Exception {
        // given
        BetaXmlCatalogFormatter formatter = new BetaXmlCatalogFormatter();
        ByteArrayOutputStream responseBody = new ByteArrayOutputStream();

        // when
        formatter.writeCatalog(List.of(SampleItineraries.madridToAmsterdamViaParis(ProviderName.BETA)), responseBody);

        // then
        Document xml = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new ByteArrayInputStream(responseBody.toByteArray()));
        XPath xpath = XPathFactory.newInstance().newXPath();
        String itineraryPath = "/SearchResponse/Itineraries/Itinerary[1]";

        assertThat(xpath.evaluate("/SearchResponse/Itineraries/@count", xml)).isEqualTo("1");
        assertThat(xpath.evaluate(itineraryPath + "/@id", xml)).isEqualTo("BETA-000001");
        assertThat(xpath.evaluate(itineraryPath + "/Pricing/TotalFare/Amount", xml)).isEqualTo("123.45");
        assertThat(xpath.evaluate(itineraryPath + "/Pricing/TotalFare/Currency", xml)).isEqualTo("EUR");
        String secondSegmentPath = itineraryPath + "/Segments/Segment[@sequence='2']";
        assertThat(xpath.evaluate(secondSegmentPath + "/Carrier/Code", xml)).isEqualTo("AF");
        assertThat(xpath.evaluate(secondSegmentPath + "/Flight/Number", xml)).isEqualTo("AF1240");
        assertThat(xpath.evaluate(secondSegmentPath + "/Departure/Airport/Code", xml)).isEqualTo("CDG");
        assertThat(xpath.evaluate(secondSegmentPath + "/Arrival/DateTime", xml)).isEqualTo("2026-12-01T13:20:00Z");
    }
}
