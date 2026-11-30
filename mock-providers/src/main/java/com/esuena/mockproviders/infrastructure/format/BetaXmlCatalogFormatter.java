package com.esuena.mockproviders.infrastructure.format;

import com.esuena.mockproviders.domain.ProviderName;
import com.esuena.mockproviders.domain.catalog.FlightSegment;
import com.esuena.mockproviders.domain.catalog.ProviderItinerary;
import org.springframework.stereotype.Component;

import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;

@Component
public class BetaXmlCatalogFormatter implements CatalogFormatter {

    private final XMLOutputFactory xmlOutputFactory = XMLOutputFactory.newInstance();

    @Override
    public void writeCatalog(List<ProviderItinerary> itineraries, OutputStream outputStream) throws IOException {
        try {
            XMLStreamWriter xmlWriter = xmlOutputFactory.createXMLStreamWriter(outputStream, "UTF-8");
            writeSearchResponse(itineraries, xmlWriter);
            xmlWriter.flush();
            xmlWriter.close();
        } catch (XMLStreamException xmlProblem) {
            throw new IOException("Could not write the Mock-Beta XML", xmlProblem);
        }
    }

    private void writeSearchResponse(List<ProviderItinerary> itineraries, XMLStreamWriter xmlWriter)
            throws XMLStreamException {
        xmlWriter.writeStartDocument("UTF-8", "1.0");
        xmlWriter.writeStartElement("SearchResponse");
        xmlWriter.writeAttribute("provider", ProviderName.BETA.name());

        xmlWriter.writeStartElement("Itineraries");
        xmlWriter.writeAttribute("count", String.valueOf(itineraries.size()));
        for (ProviderItinerary itinerary : itineraries) {
            writeItinerary(itinerary, xmlWriter);
        }
        xmlWriter.writeEndElement();

        xmlWriter.writeEndElement();
        xmlWriter.writeEndDocument();
    }

    private void writeItinerary(ProviderItinerary itinerary, XMLStreamWriter xmlWriter) throws XMLStreamException {
        xmlWriter.writeStartElement("Itinerary");
        xmlWriter.writeAttribute("id", itinerary.providerItineraryId());

        xmlWriter.writeStartElement("ValidatingCarrier");
        writeTextElement("Code", itinerary.carrierCode(), xmlWriter);
        xmlWriter.writeEndElement();

        writePricing(itinerary, xmlWriter);
        writeSegments(itinerary.segments(), xmlWriter);

        xmlWriter.writeEndElement();
    }

    private void writePricing(ProviderItinerary itinerary, XMLStreamWriter xmlWriter) throws XMLStreamException {
        xmlWriter.writeStartElement("Pricing");
        xmlWriter.writeStartElement("TotalFare");
        writeTextElement("Amount", itinerary.totalPrice().toPlainString(), xmlWriter);
        writeTextElement("Currency", itinerary.currency(), xmlWriter);
        xmlWriter.writeEndElement();
        xmlWriter.writeEndElement();
    }

    private void writeSegments(List<FlightSegment> segments, XMLStreamWriter xmlWriter) throws XMLStreamException {
        xmlWriter.writeStartElement("Segments");
        int sequence = 1;
        for (FlightSegment segment : segments) {
            writeSegment(segment, sequence, xmlWriter);
            sequence = sequence + 1;
        }
        xmlWriter.writeEndElement();
    }

    private void writeSegment(FlightSegment segment, int sequence, XMLStreamWriter xmlWriter) throws XMLStreamException {
        xmlWriter.writeStartElement("Segment");
        xmlWriter.writeAttribute("sequence", String.valueOf(sequence));

        xmlWriter.writeStartElement("Carrier");
        writeTextElement("Code", segment.carrierCode(), xmlWriter);
        xmlWriter.writeEndElement();

        xmlWriter.writeStartElement("Flight");
        writeTextElement("Number", segment.flightNumber(), xmlWriter);
        xmlWriter.writeEndElement();

        writeAirportAndTime("Departure", segment.originAirport(), segment.departureTime().toString(), xmlWriter);
        writeAirportAndTime("Arrival", segment.destinationAirport(), segment.arrivalTime().toString(), xmlWriter);

        xmlWriter.writeEndElement();
    }

    private void writeAirportAndTime(String elementName, String airportCode, String isoDateTime,
                                     XMLStreamWriter xmlWriter) throws XMLStreamException {
        xmlWriter.writeStartElement(elementName);
        xmlWriter.writeStartElement("Airport");
        writeTextElement("Code", airportCode, xmlWriter);
        xmlWriter.writeEndElement();
        writeTextElement("DateTime", isoDateTime, xmlWriter);
        xmlWriter.writeEndElement();
    }

    private void writeTextElement(String elementName, String text, XMLStreamWriter xmlWriter) throws XMLStreamException {
        xmlWriter.writeStartElement(elementName);
        xmlWriter.writeCharacters(text);
        xmlWriter.writeEndElement();
    }
}
