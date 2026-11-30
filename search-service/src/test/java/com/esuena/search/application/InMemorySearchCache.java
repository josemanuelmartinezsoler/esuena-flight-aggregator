package com.esuena.search.application;

import com.esuena.search.domain.model.PageCursor;
import com.esuena.search.domain.model.SearchCriteria;
import com.esuena.search.domain.model.SearchPage;
import com.esuena.search.domain.port.SearchCache;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public final class InMemorySearchCache implements SearchCache {

    private final Map<String, SearchPage> pagesBySearch = new HashMap<>();
    private int invalidations = 0;

    @Override
    public Optional<SearchPage> find(SearchCriteria criteria, Optional<PageCursor> afterCursor) {
        return Optional.ofNullable(pagesBySearch.get(keyFor(criteria, afterCursor)));
    }

    @Override
    public void store(SearchCriteria criteria, Optional<PageCursor> afterCursor, SearchPage page) {
        pagesBySearch.put(keyFor(criteria, afterCursor), page);
    }

    @Override
    public void invalidateAll() {
        pagesBySearch.clear();
        invalidations = invalidations + 1;
    }

    public int storedPages() {
        return pagesBySearch.size();
    }

    public int invalidations() {
        return invalidations;
    }

    private String keyFor(SearchCriteria criteria, Optional<PageCursor> afterCursor) {
        return criteria.toString() + afterCursor;
    }
}
