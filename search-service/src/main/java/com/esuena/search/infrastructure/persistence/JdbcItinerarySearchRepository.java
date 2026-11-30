package com.esuena.search.infrastructure.persistence;

import com.esuena.search.domain.model.ItinerarySummary;
import com.esuena.search.domain.model.PageCursor;
import com.esuena.search.domain.model.SearchCriteria;
import com.esuena.search.domain.model.SearchPage;
import com.esuena.search.domain.port.ItinerarySearchRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.util.List;
import java.util.Optional;

public final class JdbcItinerarySearchRepository implements ItinerarySearchRepository {

    private static final int ONE_EXTRA_ROW_TO_DETECT_NEXT_PAGE = 1;

    private final NamedParameterJdbcTemplate jdbcTemplate;
    private final ItinerarySummaryRowMapper rowMapper;

    public JdbcItinerarySearchRepository(NamedParameterJdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.rowMapper = new ItinerarySummaryRowMapper(new SegmentsJsonReader(objectMapper));
    }

    @Override
    public SearchPage findPage(SearchCriteria criteria, Optional<PageCursor> afterCursor) {
        int rowsToRead = criteria.limit() + ONE_EXTRA_ROW_TO_DETECT_NEXT_PAGE;
        KeysetSearchQuery query = KeysetSearchQuery.forSearch(criteria, afterCursor, rowsToRead);
        List<ItinerarySummary> rowsReadWithOneExtra = jdbcTemplate.query(query.sql(), query.parameters(), rowMapper);
        return SearchPage.fromRowsReadWithOneExtra(rowsReadWithOneExtra, criteria.limit());
    }
}
