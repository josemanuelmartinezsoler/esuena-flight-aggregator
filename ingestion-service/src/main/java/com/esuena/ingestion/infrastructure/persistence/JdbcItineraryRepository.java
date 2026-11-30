package com.esuena.ingestion.infrastructure.persistence;

import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.PricedItinerary;
import com.esuena.ingestion.domain.port.ItineraryRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Statement;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

// Batch upsert (500 rows) that only ever lowers prices.
// ON CONFLICT instead of SELECT-then-write: one atomic, idempotent statement, no read/write race.
// The WHERE clause skips the write when the new offer is not cheaper (less WAL, fewer index updates).
public class JdbcItineraryRepository implements ItineraryRepository {

    static final String UPSERT_KEEPING_CHEAPEST_SQL = """
            INSERT INTO itinerary (
                dedup_key, provider, carrier, flight_numbers, origin, destination,
                departure_time, arrival_time, stops, segments, base_price, final_price, currency, updated_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, CAST(? AS jsonb), ?, ?, ?, now())
            ON CONFLICT (dedup_key) DO UPDATE SET
                provider       = excluded.provider,
                carrier        = excluded.carrier,
                flight_numbers = excluded.flight_numbers,
                origin         = excluded.origin,
                destination    = excluded.destination,
                departure_time = excluded.departure_time,
                arrival_time   = excluded.arrival_time,
                stops          = excluded.stops,
                segments       = excluded.segments,
                base_price     = excluded.base_price,
                final_price    = excluded.final_price,
                currency       = excluded.currency,
                updated_at     = now()
            WHERE excluded.base_price < itinerary.base_price
            """;

    private static final String FLIGHT_NUMBER_SEPARATOR = ",";

    private final JdbcTemplate jdbcTemplate;
    private final SegmentsJsonWriter segmentsJsonWriter;
    private final int batchSize;

    public JdbcItineraryRepository(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper, int batchSize) {
        if (batchSize <= 0) {
            throw new IllegalArgumentException("The batch size must be positive");
        }
        this.jdbcTemplate = jdbcTemplate;
        this.segmentsJsonWriter = new SegmentsJsonWriter(objectMapper);
        this.batchSize = batchSize;
    }

    @Override
    @Transactional
    public int saveKeepingCheapest(List<PricedItinerary> pricedItineraries) {
        List<PricedItinerary> itinerariesInLockOrder = new ArrayList<>(pricedItineraries);
        itinerariesInLockOrder.sort(new PricedItineraryByDedupKeyOrder());

        int insertedOrCheaperRows = 0;
        for (int batchStart = 0; batchStart < itinerariesInLockOrder.size(); batchStart += batchSize) {
            int batchEnd = Math.min(batchStart + batchSize, itinerariesInLockOrder.size());
            List<PricedItinerary> batch = itinerariesInLockOrder.subList(batchStart, batchEnd);
            insertedOrCheaperRows = insertedOrCheaperRows + upsertBatch(batch);
        }
        return insertedOrCheaperRows;
    }

    private int upsertBatch(List<PricedItinerary> batch) {
        List<Object[]> rowsToUpsert = new ArrayList<>();
        for (PricedItinerary pricedItinerary : batch) {
            rowsToUpsert.add(toSqlParameters(pricedItinerary));
        }
        int[] affectedRowsPerStatement = jdbcTemplate.batchUpdate(UPSERT_KEEPING_CHEAPEST_SQL, rowsToUpsert);
        return countRowsThatChanged(affectedRowsPerStatement);
    }

    private int countRowsThatChanged(int[] affectedRowsPerStatement) {
        int changedRows = 0;
        for (int affectedRows : affectedRowsPerStatement) {
            if (affectedRows > 0 || affectedRows == Statement.SUCCESS_NO_INFO) {
                changedRows = changedRows + 1;
            }
        }
        return changedRows;
    }

    private Object[] toSqlParameters(PricedItinerary pricedItinerary) {
        Itinerary itinerary = pricedItinerary.itinerary();
        return new Object[] {
                pricedItinerary.dedupKey().value(),
                itinerary.provider().name(),
                itinerary.carrier().value(),
                String.join(FLIGHT_NUMBER_SEPARATOR, itinerary.flightNumbers()),
                itinerary.origin().value(),
                itinerary.destination().value(),
                OffsetDateTime.ofInstant(itinerary.departureTime(), ZoneOffset.UTC),
                OffsetDateTime.ofInstant(itinerary.arrivalTime(), ZoneOffset.UTC),
                itinerary.stopCount(),
                segmentsJsonWriter.toJson(itinerary.segments()),
                itinerary.basePrice().amount(),
                pricedItinerary.finalPrice().amount(),
                itinerary.basePrice().currency()
        };
    }
}
