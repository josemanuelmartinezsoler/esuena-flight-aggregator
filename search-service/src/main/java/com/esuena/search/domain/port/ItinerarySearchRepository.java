package com.esuena.search.domain.port;

import com.esuena.search.domain.model.PageCursor;
import com.esuena.search.domain.model.SearchCriteria;
import com.esuena.search.domain.model.SearchPage;

import java.util.Optional;

public interface ItinerarySearchRepository {

    SearchPage findPage(SearchCriteria criteria, Optional<PageCursor> afterCursor);
}
