package com.esuena.ingestion.infrastructure.provider.beta;

import com.esuena.ingestion.domain.model.AirportCode;
import com.esuena.ingestion.domain.model.CarrierCode;
import com.esuena.ingestion.domain.model.FlightSegment;
import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.Money;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.infrastructure.provider.MalformedProviderResponseException;
import com.esuena.ingestion.infrastructure.provider.MalformedRecordTally;
import com.esuena.ingestion.infrastructure.provider.ProviderResponseParser;

import javax.xml.XMLConstants;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public final class BetaXmlResponseParser implements ProviderResponseParser {

    private final XMLInputFactory xmlInputFactory = createSecureXmlInputFactory();

    // XXE: a provider response must never make us read local files or call other hosts. DTDs and external
    // entities are off, and the empty access lists also block any external DTD or schema the JDK might fetch.
    private static XMLInputFactory createSecureXmlInputFactory() {
        XMLInputFactory factory = XMLInputFactory.newInstance();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        factory.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        return factory;
    }

    @Override
    public List<Itinerary> parse(InputStream responseBody) {
        MalformedRecordTally malformedRecordTally = new MalformedRecordTally(ProviderName.BETA);
        try {
            XMLStreamReader xmlReader = xmlInputFactory.createXMLStreamReader(responseBody);
            try {
                List<Itinerary> itineraries = readAllItineraries(xmlReader, malformedRecordTally);
                malformedRecordTally.logTotalIfAny();
                return itineraries;
            } finally {
                xmlReader.close();
            }
        } catch (XMLStreamException brokenXml) {
            throw new MalformedProviderResponseException("Malformed XML: " + brokenXml.getMessage(), brokenXml);
        }
    }

    private List<Itinerary> readAllItineraries(XMLStreamReader xmlReader, MalformedRecordTally malformedRecordTally)
            throws XMLStreamException {
        List<Itinerary> itineraries = new ArrayList<>();
        boolean sawSearchResponse = false;
        while (xmlReader.hasNext()) {
            int event = xmlReader.next();
            if (event != XMLStreamConstants.START_ELEMENT) {
                continue;
            }
            String elementName = xmlReader.getLocalName();
            if (elementName.equals("SearchResponse")) {
                sawSearchResponse = true;
            } else if (elementName.equals("Itinerary")) {
                BetaItineraryDraft draft = readItinerary(xmlReader);
                addIfTranslatable(draft, itineraries, malformedRecordTally);
            }
        }
        if (!sawSearchResponse) {
            throw new MalformedProviderResponseException("The root tag <SearchResponse> is missing");
        }
        return itineraries;
    }

    private BetaItineraryDraft readItinerary(XMLStreamReader xmlReader) throws XMLStreamException {
        BetaItineraryDraft draft = new BetaItineraryDraft(xmlReader.getAttributeValue(null, "id"));
        while (xmlReader.hasNext()) {
            int event = xmlReader.next();
            if (isEndOf("Itinerary", event, xmlReader)) {
                return draft;
            }
            if (event == XMLStreamConstants.START_ELEMENT) {
                readItineraryChild(xmlReader.getLocalName(), xmlReader, draft);
            }
        }
        throw new MalformedProviderResponseException("The XML ends in the middle of an <Itinerary>");
    }

    private void readItineraryChild(String elementName, XMLStreamReader xmlReader, BetaItineraryDraft draft)
            throws XMLStreamException {
        switch (elementName) {
            case "ValidatingCarrier" -> draft.carrierCode = readNestedCode(xmlReader);
            case "Amount" -> draft.amount = xmlReader.getElementText().trim();
            case "Currency" -> draft.currency = xmlReader.getElementText().trim();
            case "Segment" -> draft.segments.add(readSegment(xmlReader));
            default -> {
            }
        }
    }

    private BetaSegmentDraft readSegment(XMLStreamReader xmlReader) throws XMLStreamException {
        BetaSegmentDraft segmentDraft = new BetaSegmentDraft();
        while (xmlReader.hasNext()) {
            int event = xmlReader.next();
            if (isEndOf("Segment", event, xmlReader)) {
                return segmentDraft;
            }
            if (event == XMLStreamConstants.START_ELEMENT) {
                readSegmentChild(xmlReader.getLocalName(), xmlReader, segmentDraft);
            }
        }
        throw new MalformedProviderResponseException("The XML ends in the middle of a <Segment>");
    }

    private void readSegmentChild(String elementName, XMLStreamReader xmlReader, BetaSegmentDraft segmentDraft)
            throws XMLStreamException {
        switch (elementName) {
            case "Number" -> segmentDraft.flightNumber = xmlReader.getElementText().trim();
            case "Departure" -> segmentDraft.departure = readAirportAndTime("Departure", xmlReader);
            case "Arrival" -> segmentDraft.arrival = readAirportAndTime("Arrival", xmlReader);
            default -> {
            }
        }
    }

    private BetaAirportAndTime readAirportAndTime(String wrapperElementName, XMLStreamReader xmlReader)
            throws XMLStreamException {
        String airportCode = null;
        String isoDateTime = null;
        while (xmlReader.hasNext()) {
            int event = xmlReader.next();
            if (isEndOf(wrapperElementName, event, xmlReader)) {
                return new BetaAirportAndTime(airportCode, isoDateTime);
            }
            if (event == XMLStreamConstants.START_ELEMENT && xmlReader.getLocalName().equals("Code")) {
                airportCode = xmlReader.getElementText().trim();
            } else if (event == XMLStreamConstants.START_ELEMENT && xmlReader.getLocalName().equals("DateTime")) {
                isoDateTime = xmlReader.getElementText().trim();
            }
        }
        throw new MalformedProviderResponseException("The XML ends in the middle of a <" + wrapperElementName + ">");
    }

    private String readNestedCode(XMLStreamReader xmlReader) throws XMLStreamException {
        while (xmlReader.hasNext()) {
            int event = xmlReader.next();
            if (event == XMLStreamConstants.START_ELEMENT && xmlReader.getLocalName().equals("Code")) {
                return xmlReader.getElementText().trim();
            }
        }
        throw new MalformedProviderResponseException("An expected <Code> is missing");
    }

    private boolean isEndOf(String elementName, int event, XMLStreamReader xmlReader) {
        return event == XMLStreamConstants.END_ELEMENT && xmlReader.getLocalName().equals(elementName);
    }

    private void addIfTranslatable(
            BetaItineraryDraft draft, List<Itinerary> itineraries, MalformedRecordTally malformedRecordTally) {
        try {
            itineraries.add(toItinerary(draft));
        } catch (RuntimeException invalidRecord) {
            malformedRecordTally.recordSkipped(draft.providerItineraryId, invalidRecord);
        }
    }

    private Itinerary toItinerary(BetaItineraryDraft draft) {
        List<FlightSegment> segments = new ArrayList<>();
        for (BetaSegmentDraft segmentDraft : draft.segments) {
            segments.add(toFlightSegment(segmentDraft));
        }
        return new Itinerary(
                ProviderName.BETA,
                CarrierCode.of(draft.carrierCode),
                segments,
                new Money(new BigDecimal(draft.amount), draft.currency));
    }

    private FlightSegment toFlightSegment(BetaSegmentDraft segmentDraft) {
        if (segmentDraft.departure == null || segmentDraft.arrival == null) {
            throw new IllegalArgumentException("Leg without <Departure> or <Arrival>");
        }
        return new FlightSegment(
                segmentDraft.flightNumber,
                AirportCode.of(segmentDraft.departure.airportCode()),
                AirportCode.of(segmentDraft.arrival.airportCode()),
                Instant.parse(segmentDraft.departure.isoDateTime()),
                Instant.parse(segmentDraft.arrival.isoDateTime()));
    }

    private static final class BetaItineraryDraft {
        private final String providerItineraryId;
        private String carrierCode;
        private String amount;
        private String currency;
        private final List<BetaSegmentDraft> segments = new ArrayList<>();

        private BetaItineraryDraft(String providerItineraryId) {
            this.providerItineraryId = providerItineraryId;
        }
    }

    private static final class BetaSegmentDraft {
        private String flightNumber;
        private BetaAirportAndTime departure;
        private BetaAirportAndTime arrival;
    }

    private record BetaAirportAndTime(String airportCode, String isoDateTime) {
    }
}
