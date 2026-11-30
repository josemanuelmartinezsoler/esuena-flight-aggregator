package com.esuena.ingestion.infrastructure.provider;

public final class ProviderSampleResponses {

    public static final String ALPHA_JSON = """
            [{"id":"ALPHA-000001","carrier":"AF","totalPrice":123.45,"currency":"EUR","segments":[\
            {"carrier":"AF","flightNumber":"AF1001","origin":"MAD","destination":"CDG",\
            "departureTime":"2026-12-01T08:30:00Z","arrivalTime":"2026-12-01T10:35:00Z"},\
            {"carrier":"AF","flightNumber":"AF1240","origin":"CDG","destination":"AMS",\
            "departureTime":"2026-12-01T12:00:00Z","arrivalTime":"2026-12-01T13:20:00Z"}]}]""";

    public static final String BETA_XML = """
            <?xml version="1.0" encoding="UTF-8"?><SearchResponse provider="BETA"><Itineraries count="1">\
            <Itinerary id="BETA-000001"><ValidatingCarrier><Code>AF</Code></ValidatingCarrier>\
            <Pricing><TotalFare><Amount>123.45</Amount><Currency>EUR</Currency></TotalFare></Pricing>\
            <Segments>\
            <Segment sequence="1"><Carrier><Code>AF</Code></Carrier><Flight><Number>AF1001</Number></Flight>\
            <Departure><Airport><Code>MAD</Code></Airport><DateTime>2026-12-01T08:30:00Z</DateTime></Departure>\
            <Arrival><Airport><Code>CDG</Code></Airport><DateTime>2026-12-01T10:35:00Z</DateTime></Arrival></Segment>\
            <Segment sequence="2"><Carrier><Code>AF</Code></Carrier><Flight><Number>AF1240</Number></Flight>\
            <Departure><Airport><Code>CDG</Code></Airport><DateTime>2026-12-01T12:00:00Z</DateTime></Departure>\
            <Arrival><Airport><Code>AMS</Code></Airport><DateTime>2026-12-01T13:20:00Z</DateTime></Arrival></Segment>\
            </Segments></Itinerary></Itineraries></SearchResponse>""";

    public static final String GAMMA_CSV_HEADER =
            "itinerary_id,carrier,total_price,currency,flight_numbers,origins,destinations,departures_utc,arrivals_utc";

    public static final String GAMMA_CSV_SAMPLE_LINE = "GAMMA-000001,AF,123.45,EUR,AF1001|AF1240,MAD|CDG,CDG|AMS,"
            + "2026-12-01T08:30:00Z|2026-12-01T12:00:00Z,2026-12-01T10:35:00Z|2026-12-01T13:20:00Z";

    public static final String GAMMA_CSV = GAMMA_CSV_HEADER + "\n" + GAMMA_CSV_SAMPLE_LINE + "\n";

    private ProviderSampleResponses() {
    }
}
