package com.esuena.search.infrastructure.cache;

import com.esuena.search.domain.model.ItinerarySummary;
import com.esuena.search.domain.model.PageCursor;
import com.esuena.search.domain.model.SearchPage;
import com.esuena.search.domain.model.SegmentSummary;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

final class CachedSearchPageMapper {

    CachedSearchPage toCached(SearchPage page) {
        List<CachedItinerary> cachedItems = new ArrayList<>();
        for (ItinerarySummary itinerary : page.items()) {
            cachedItems.add(toCachedItinerary(itinerary));
        }
        if (page.hasNextPage()) {
            return new CachedSearchPage(cachedItems, page.nextCursor().lastFinalPrice(), page.nextCursor().lastId());
        }
        return new CachedSearchPage(cachedItems, null, null);
    }

    SearchPage fromCached(CachedSearchPage cachedPage) {
        List<ItinerarySummary> items = new ArrayList<>();
        for (CachedItinerary cachedItinerary : cachedPage.items()) {
            items.add(fromCachedItinerary(cachedItinerary));
        }
        if (cachedPage.nextCursorPrice() == null || cachedPage.nextCursorId() == null) {
            return SearchPage.lastPage(items);
        }
        PageCursor nextCursor = new PageCursor(cachedPage.nextCursorPrice(), cachedPage.nextCursorId());
        return new SearchPage(items, nextCursor);
    }

    private CachedItinerary toCachedItinerary(ItinerarySummary itinerary) {
        List<CachedSegment> cachedSegments = new ArrayList<>();
        for (SegmentSummary segment : itinerary.segments()) {
            cachedSegments.add(new CachedSegment(
                    segment.flightNumber(),
                    segment.origin(),
                    segment.destination(),
                    segment.departureTime().toString(),
                    segment.arrivalTime().toString()));
        }
        return new CachedItinerary(
                itinerary.id(),
                itinerary.provider(),
                itinerary.carrier(),
                itinerary.flightNumbers(),
                itinerary.origin(),
                itinerary.destination(),
                itinerary.departureTime().toString(),
                itinerary.arrivalTime().toString(),
                itinerary.stops(),
                cachedSegments,
                itinerary.finalPrice(),
                itinerary.currency());
    }

    private ItinerarySummary fromCachedItinerary(CachedItinerary cachedItinerary) {
        List<SegmentSummary> segments = new ArrayList<>();
        for (CachedSegment cachedSegment : cachedItinerary.segments()) {
            segments.add(new SegmentSummary(
                    cachedSegment.flightNumber(),
                    cachedSegment.origin(),
                    cachedSegment.destination(),
                    Instant.parse(cachedSegment.departureTime()),
                    Instant.parse(cachedSegment.arrivalTime())));
        }
        return new ItinerarySummary(
                cachedItinerary.id(),
                cachedItinerary.provider(),
                cachedItinerary.carrier(),
                cachedItinerary.flightNumbers(),
                cachedItinerary.origin(),
                cachedItinerary.destination(),
                Instant.parse(cachedItinerary.departureTime()),
                Instant.parse(cachedItinerary.arrivalTime()),
                cachedItinerary.stops(),
                segments,
                cachedItinerary.finalPrice(),
                cachedItinerary.currency());
    }
}
