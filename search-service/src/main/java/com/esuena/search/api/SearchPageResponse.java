package com.esuena.search.api;

import com.esuena.search.domain.model.ItinerarySummary;
import com.esuena.search.domain.model.SearchPage;
import com.esuena.search.infrastructure.cursor.PageCursorCodec;

import java.util.ArrayList;
import java.util.List;

public record SearchPageResponse(List<ItineraryResponse> items, String nextCursor, int count) {

    static SearchPageResponse from(SearchPage page, PageCursorCodec cursorCodec) {
        List<ItineraryResponse> itemResponses = new ArrayList<>();
        for (ItinerarySummary itinerary : page.items()) {
            itemResponses.add(ItineraryResponse.from(itinerary));
        }
        String encodedNextCursor = null;
        if (page.hasNextPage()) {
            encodedNextCursor = cursorCodec.encode(page.nextCursor());
        }
        return new SearchPageResponse(itemResponses, encodedNextCursor, page.count());
    }
}
