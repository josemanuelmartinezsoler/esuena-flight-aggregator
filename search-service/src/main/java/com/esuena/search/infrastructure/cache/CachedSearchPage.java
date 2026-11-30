package com.esuena.search.infrastructure.cache;

import java.math.BigDecimal;
import java.util.List;

record CachedSearchPage(
        List<CachedItinerary> items,
        BigDecimal nextCursorPrice,
        Long nextCursorId) {
}
