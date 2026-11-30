\pset pager off

SELECT final_price AS cursor_final_price, id AS cursor_id
FROM itinerary
ORDER BY final_price, id
OFFSET 499999 LIMIT 1
\gset

\echo
\echo '=== 1) First page (no filters): keyset and offset are the same'
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
SELECT id, provider, carrier, flight_numbers, origin, destination,
       departure_time, arrival_time, stops, segments, final_price, currency
FROM itinerary
ORDER BY final_price, id
LIMIT 21;

\echo
\echo '=== 2) Deep page with OFFSET 500000 (what we do NOT do)'
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
SELECT id, provider, carrier, flight_numbers, origin, destination,
       departure_time, arrival_time, stops, segments, final_price, currency
FROM itinerary
ORDER BY final_price, id
OFFSET 500000 LIMIT 21;

\echo
\echo '=== 3) The SAME deep page with KEYSET (what the search-service does)'
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
SELECT id, provider, carrier, flight_numbers, origin, destination,
       departure_time, arrival_time, stops, segments, final_price, currency
FROM itinerary
WHERE (final_price, id) > (:cursor_final_price, :cursor_id)
ORDER BY final_price, id
LIMIT 21;

\echo
\echo '=== 4) Route filter (MAD -> CDG) with keyset: index (origin, destination, final_price, id)'
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
SELECT id, provider, carrier, flight_numbers, origin, destination,
       departure_time, arrival_time, stops, segments, final_price, currency
FROM itinerary
WHERE origin = 'MAD' AND destination = 'CDG' AND final_price <= 300
  AND (final_price, id) > (100.00, 0)
ORDER BY final_price, id
LIMIT 21;

\echo
\echo '=== 5) Airline filter (IB) with keyset: index (carrier, final_price, id)'
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
SELECT id, provider, carrier, flight_numbers, origin, destination,
       departure_time, arrival_time, stops, segments, final_price, currency
FROM itinerary
WHERE carrier = 'IB' AND (final_price, id) > (:cursor_final_price, :cursor_id)
ORDER BY final_price, id
LIMIT 21;
