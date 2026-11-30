package com.esuena.search.infrastructure.persistence;

import com.esuena.search.domain.model.PageCursor;
import com.esuena.search.domain.model.SearchCriteria;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// Keyset pagination: WHERE (final_price, id) > (last price, last id) ORDER BY final_price, id. Cost is constant at any depth, unlike OFFSET.
final class KeysetSearchQuery {

    private static final String SELECT_ITINERARY_COLUMNS = """
            SELECT id, provider, carrier, flight_numbers, origin, destination,
                   departure_time, arrival_time, stops, segments, final_price, currency
            FROM itinerary""";

    private static final String ORDER_BY_PRICE_THEN_ID = "ORDER BY final_price, id";

    private final List<String> whereConditions = new ArrayList<>();
    private final MapSqlParameterSource parameters = new MapSqlParameterSource();

    private KeysetSearchQuery() {
    }

    static KeysetSearchQuery forSearch(SearchCriteria criteria, Optional<PageCursor> afterCursor, int rowsToRead) {
        KeysetSearchQuery query = new KeysetSearchQuery();
        query.addFilters(criteria);
        if (afterCursor.isPresent()) {
            query.startAfter(afterCursor.get());
        }
        query.parameters.addValue("rowsToRead", rowsToRead);
        return query;
    }

    String sql() {
        StringBuilder sql = new StringBuilder(SELECT_ITINERARY_COLUMNS);
        if (!whereConditions.isEmpty()) {
            sql.append("\nWHERE ").append(String.join(" AND ", whereConditions));
        }
        sql.append('\n').append(ORDER_BY_PRICE_THEN_ID);
        sql.append("\nLIMIT :rowsToRead");
        return sql.toString();
    }

    MapSqlParameterSource parameters() {
        return parameters;
    }

    private void addFilters(SearchCriteria criteria) {
        if (criteria.hasOriginFilter()) {
            addCondition("origin = :origin", "origin", criteria.origin());
        }
        if (criteria.hasDestinationFilter()) {
            addCondition("destination = :destination", "destination", criteria.destination());
        }
        if (criteria.hasCarrierFilter()) {
            addCondition("carrier = :carrier", "carrier", criteria.carrier());
        }
        if (criteria.hasMaxPriceFilter()) {
            addCondition("final_price <= :maxPrice", "maxPrice", criteria.maxPrice());
        }
    }

    private void startAfter(PageCursor cursor) {
        whereConditions.add("(final_price, id) > (:lastFinalPrice, :lastId)");
        parameters.addValue("lastFinalPrice", cursor.lastFinalPrice());
        parameters.addValue("lastId", cursor.lastId());
    }

    private void addCondition(String sqlCondition, String parameterName, Object parameterValue) {
        whereConditions.add(sqlCondition);
        parameters.addValue(parameterName, parameterValue);
    }
}
