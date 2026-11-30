package com.esuena.search.application;

import com.esuena.search.domain.model.PageCursor;
import com.esuena.search.domain.model.SearchCriteria;
import com.esuena.search.domain.model.SearchPage;
import com.esuena.search.domain.port.ItinerarySearchRepository;
import com.esuena.search.domain.port.SearchCache;

import java.util.Optional;

// Cache-aside: read Redis, on miss read Postgres and store. The cache is never the source of truth.
public final class SearchItinerariesUseCase {

    private final SearchCache searchCache;
    private final ItinerarySearchRepository itinerarySearchRepository;

    public SearchItinerariesUseCase(SearchCache searchCache, ItinerarySearchRepository itinerarySearchRepository) {
        this.searchCache = searchCache;
        this.itinerarySearchRepository = itinerarySearchRepository;
    }

    public SearchPage search(SearchCriteria criteria, Optional<PageCursor> afterCursor) {
        Optional<SearchPage> cachedPage = searchCache.find(criteria, afterCursor);
        if (cachedPage.isPresent()) {
            return cachedPage.get();
        }
        SearchPage freshPage = itinerarySearchRepository.findPage(criteria, afterCursor);
        searchCache.store(criteria, afterCursor, freshPage);
        return freshPage;
    }
}
