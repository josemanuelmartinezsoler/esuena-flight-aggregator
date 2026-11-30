package com.esuena.search.domain.port;

import com.esuena.search.domain.model.PageCursor;
import com.esuena.search.domain.model.SearchCriteria;
import com.esuena.search.domain.model.SearchPage;

import java.util.Optional;

public interface SearchCache {

    Optional<SearchPage> find(SearchCriteria criteria, Optional<PageCursor> afterCursor);

    void store(SearchCriteria criteria, Optional<PageCursor> afterCursor, SearchPage page);

    void invalidateAll();
}
