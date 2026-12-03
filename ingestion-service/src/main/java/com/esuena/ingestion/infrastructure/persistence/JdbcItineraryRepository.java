package com.esuena.ingestion.infrastructure.persistence;

import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.PricedItinerary;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.domain.port.ItineraryRepository;
import com.esuena.ingestion.domain.pricing.MarkupPolicy;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Statement;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// Batch upsert (500 rows) that only ever lowers the final price the customer pays.
// ON CONFLICT instead of SELECT-then-write: one atomic, idempotent statement, no read/write race.
// The WHERE clause compares final_price, not base_price: with per-provider markups the cheapest base price may not be the cheapest final price.
// It also skips the write when the new offer is not cheaper (less WAL, fewer index updates).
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
            WHERE excluded.final_price < itinerary.final_price
            """;

    // Rounding parity: Postgres round(numeric, 2) rounds half away from zero, which equals MarkupPolicy's HALF_UP
    // because base prices are never negative (CHECK in V1). The integration test compares both.
    static final String REPRICE_CHUNK_SQL = """
            UPDATE itinerary SET final_price = round(base_price * ?, 2), updated_at = now()
            WHERE id BETWEEN ? AND ? AND provider = ? AND final_price <> round(base_price * ?, 2)
            """;

    private static final String SELECT_LOWEST_ID_SQL = "SELECT min(id) FROM itinerary";
    private static final String SELECT_HIGHEST_ID_SQL = "SELECT max(id) FROM itinerary";
    private static final String SELECT_APPLIED_MARKUP_SQL = "SELECT markup_percentage FROM applied_markup WHERE provider = ?";
    private static final String REMEMBER_APPLIED_MARKUP_SQL = """
            INSERT INTO applied_markup (provider, markup_percentage, applied_at) VALUES (?, ?, now())
            ON CONFLICT (provider) DO UPDATE SET
                markup_percentage = excluded.markup_percentage,
                applied_at        = excluded.applied_at
            """;

    private static final long REPRICE_CHUNK_SIZE = 10_000L;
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

    @Override
    public Optional<BigDecimal> appliedMarkupPercentage(ProviderName provider) {
        List<BigDecimal> recordedPercentages = jdbcTemplate.queryForList(
                SELECT_APPLIED_MARKUP_SQL, BigDecimal.class, provider.name());
        if (recordedPercentages.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(recordedPercentages.get(0));
    }

    // Walks the primary key in chunks. Each UPDATE autocommits, so every chunk is a short transaction and
    // the table is never locked as a whole. Idempotent: a chunk already repriced matches nothing, so a crash is fixed on the next start.
    @Override
    public int repriceFinalPrices(ProviderName provider, MarkupPolicy markupPolicy) {
        Long lowestId = jdbcTemplate.queryForObject(SELECT_LOWEST_ID_SQL, Long.class);
        Long highestId = jdbcTemplate.queryForObject(SELECT_HIGHEST_ID_SQL, Long.class);
        if (lowestId == null || highestId == null) {
            return 0;
        }
        int repricedRows = 0;
        for (long chunkStart = lowestId; chunkStart <= highestId; chunkStart += REPRICE_CHUNK_SIZE) {
            long chunkEnd = chunkStart + REPRICE_CHUNK_SIZE - 1;
            repricedRows = repricedRows + repriceChunk(provider, markupPolicy, chunkStart, chunkEnd);
        }
        return repricedRows;
    }

    @Override
    public void rememberAppliedMarkup(ProviderName provider, BigDecimal markupPercentage) {
        jdbcTemplate.update(REMEMBER_APPLIED_MARKUP_SQL, provider.name(), markupPercentage);
    }

    private int repriceChunk(ProviderName provider, MarkupPolicy markupPolicy, long firstId, long lastId) {
        BigDecimal priceMultiplier = markupPolicy.priceMultiplier();
        return jdbcTemplate.update(REPRICE_CHUNK_SQL,
                priceMultiplier, firstId, lastId, provider.name(), priceMultiplier);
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
