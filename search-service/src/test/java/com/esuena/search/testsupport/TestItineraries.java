package com.esuena.search.testsupport;

import com.esuena.search.domain.model.ItinerarySummary;
import com.esuena.search.domain.model.SearchPage;
import com.esuena.search.domain.model.SegmentSummary;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class TestItineraries {

    private static final Instant DEPARTURE = Instant.parse("2026-12-01T08:30:00Z");
    private static final Instant ARRIVAL = Instant.parse("2026-12-01T10:35:00Z");

    private TestItineraries() {
    }

    public static ItinerarySummary directMadridToParis(long id, String finalPrice) {
        SegmentSummary onlySegment = new SegmentSummary("AF" + id, "MAD", "CDG", DEPARTURE, ARRIVAL);
        return new ItinerarySummary(id, "ALPHA", "AF", List.of("AF" + id), "MAD", "CDG",
                DEPARTURE, ARRIVAL, 0, List.of(onlySegment), new BigDecimal(finalPrice), "EUR");
    }

    public static SearchPage lastPageWith(ItinerarySummary... itineraries) {
        return SearchPage.lastPage(List.of(itineraries));
    }
}
