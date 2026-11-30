package com.esuena.search.application;

import com.esuena.search.domain.model.PageCursor;
import com.esuena.search.domain.model.SearchCriteria;
import com.esuena.search.domain.model.SearchPage;
import com.esuena.search.domain.port.ItinerarySearchRepository;

import java.util.Optional;

public final class CountingItinerarySearchRepository implements ItinerarySearchRepository {

    private final SearchPage pageToReturn;
    private int queries = 0;

    public CountingItinerarySearchRepository(SearchPage pageToReturn) {
        this.pageToReturn = pageToReturn;
    }

    @Override
    public SearchPage findPage(SearchCriteria criteria, Optional<PageCursor> afterCursor) {
        queries = queries + 1;
        return pageToReturn;
    }

    public int queries() {
        return queries;
    }
}
