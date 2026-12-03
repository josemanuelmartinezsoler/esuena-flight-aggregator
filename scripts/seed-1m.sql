\timing on

WITH catalog AS (
    SELECT ARRAY['MAD','BCN','CDG','ORY','LHR','LGW','FCO','MXP','AMS','FRA',
                 'MUC','LIS','OPO','DUB','BRU','VIE','ZRH','CPH','ARN','ATH'] AS airports,
           ARRAY['IB','VY','AF','BA','LH','KL','AZ','TP','FR','U2'] AS carriers,
           ARRAY['ALPHA','BETA','GAMMA'] AS providers
),

row_choices AS (
    SELECT n,
           n % 20                                   AS origin_index,
           1 + (n / 20) % 19                        AS destination_offset,
           1 + (n / 7) % 18                         AS raw_hub_offset,
           n % 10                                   AS carrier_index,
           n % 3                                    AS provider_index,
           CASE WHEN n % 10 < 7 THEN 0 ELSE 1 END   AS stops,
           TIMESTAMPTZ '2026-12-01 06:00:00+00'
               + ((n % 90) * INTERVAL '1 day')
               + (((n / 90) % 64) * INTERVAL '15 minutes') AS departure_time,
           30 + ((n::bigint * 7919) % 87000) / 100.0 AS base_price
    FROM generate_series(1, 1000000) AS n
),

itinerary_values AS (
    SELECT r.n,
           c.providers[r.provider_index + 1]                              AS provider,
           c.carriers[r.carrier_index + 1]                                AS carrier,
           c.airports[r.origin_index + 1]                                 AS origin,
           c.airports[(r.origin_index + r.destination_offset) % 20 + 1]   AS destination,
           c.airports[(r.origin_index
                       + CASE WHEN r.raw_hub_offset >= r.destination_offset
                              THEN r.raw_hub_offset + 1
                              ELSE r.raw_hub_offset END) % 20 + 1]        AS hub,
           c.carriers[r.carrier_index + 1] || (1000 + r.n % 9000)         AS first_flight_number,
           c.carriers[r.carrier_index + 1] || (1000 + (r.n + 37) % 9000)  AS second_flight_number,
           r.stops,
           r.departure_time,
           round(r.base_price, 2)                                         AS base_price
    FROM row_choices r
    CROSS JOIN catalog c
)

INSERT INTO itinerary (dedup_key, provider, carrier, flight_numbers, origin, destination,
                       departure_time, arrival_time, stops, segments,
                       base_price, final_price, currency)
SELECT
    'seed' || left(encode(sha256(('seed-' || v.n)::bytea), 'hex'), 60),
    v.provider,
    v.carrier,
    CASE WHEN v.stops = 0 THEN v.first_flight_number
         ELSE v.first_flight_number || ',' || v.second_flight_number END,
    v.origin,
    v.destination,
    v.departure_time,
    CASE WHEN v.stops = 0 THEN v.departure_time + INTERVAL '2 hours'
         ELSE v.departure_time + INTERVAL '4 hours' END,
    v.stops,
    CASE WHEN v.stops = 0 THEN
        jsonb_build_array(jsonb_build_object(
            'flightNumber', v.first_flight_number, 'origin', v.origin, 'destination', v.destination,
            'departureTime', v.departure_time,
            'arrivalTime', v.departure_time + INTERVAL '2 hours'))
    ELSE
        jsonb_build_array(
            jsonb_build_object(
                'flightNumber', v.first_flight_number, 'origin', v.origin, 'destination', v.hub,
                'departureTime', v.departure_time,
                'arrivalTime', v.departure_time + INTERVAL '90 minutes'),
            jsonb_build_object(
                'flightNumber', v.second_flight_number, 'origin', v.hub, 'destination', v.destination,
                'departureTime', v.departure_time + INTERVAL '150 minutes',
                'arrivalTime', v.departure_time + INTERVAL '4 hours'))
    END,
    v.base_price,
    round(v.base_price * (1 + coalesce(am.markup_percentage, 5) / 100), 2),
    'EUR'
FROM itinerary_values v
LEFT JOIN applied_markup am ON am.provider = v.provider
ON CONFLICT (dedup_key) DO NOTHING;

ANALYZE itinerary;

SELECT count(*) AS total_itineraries,
       count(*) FILTER (WHERE dedup_key LIKE 'seed%') AS synthetic_itineraries,
       pg_size_pretty(pg_total_relation_size('itinerary')) AS table_size_with_indexes
FROM itinerary;
