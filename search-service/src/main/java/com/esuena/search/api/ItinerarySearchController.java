package com.esuena.search.api;

import com.esuena.search.application.SearchItinerariesUseCase;
import com.esuena.search.domain.model.PageCursor;
import com.esuena.search.domain.model.SearchCriteria;
import com.esuena.search.domain.model.SearchPage;
import com.esuena.search.infrastructure.cursor.PageCursorCodec;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.Optional;

@RestController
@RequestMapping("/api/itineraries")
public class ItinerarySearchController {

    private final SearchItinerariesUseCase searchItinerariesUseCase;
    private final PageCursorCodec pageCursorCodec;

    public ItinerarySearchController(SearchItinerariesUseCase searchItinerariesUseCase, PageCursorCodec pageCursorCodec) {
        this.searchItinerariesUseCase = searchItinerariesUseCase;
        this.pageCursorCodec = pageCursorCodec;
    }

    @GetMapping
    public SearchPageResponse searchItineraries(
            @RequestParam(required = false) String origin,
            @RequestParam(required = false) String destination,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) String carrier,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String cursor) {
        SearchCriteria criteria = new SearchCriteria(origin, destination, maxPrice, carrier, limitOrDefault(limit));
        Optional<PageCursor> afterCursor = decodeCursorIfPresent(cursor);
        SearchPage page = searchItinerariesUseCase.search(criteria, afterCursor);
        return SearchPageResponse.from(page, pageCursorCodec);
    }

    private int limitOrDefault(Integer requestedLimit) {
        if (requestedLimit == null) {
            return SearchCriteria.DEFAULT_LIMIT;
        }
        return requestedLimit;
    }

    private Optional<PageCursor> decodeCursorIfPresent(String encodedCursor) {
        if (encodedCursor == null || encodedCursor.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(pageCursorCodec.decode(encodedCursor));
    }
}
