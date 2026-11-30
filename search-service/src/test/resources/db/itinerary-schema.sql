CREATE TABLE itinerary (
    id              BIGSERIAL      PRIMARY KEY,
    dedup_key       CHAR(64)       NOT NULL UNIQUE,
    provider        VARCHAR(16)    NOT NULL,
    carrier         VARCHAR(3)     NOT NULL,
    flight_numbers  VARCHAR(128)   NOT NULL,
    origin          CHAR(3)        NOT NULL,
    destination     CHAR(3)        NOT NULL,
    departure_time  TIMESTAMPTZ    NOT NULL,
    arrival_time    TIMESTAMPTZ    NOT NULL,
    stops           SMALLINT       NOT NULL CHECK (stops >= 0),
    segments        JSONB          NOT NULL,
    base_price      NUMERIC(12, 2) NOT NULL CHECK (base_price >= 0),
    final_price     NUMERIC(12, 2) NOT NULL CHECK (final_price >= base_price),
    currency        CHAR(3)        NOT NULL,
    updated_at      TIMESTAMPTZ    NOT NULL DEFAULT now()
);

CREATE INDEX idx_itinerary_route_price ON itinerary (origin, destination, final_price, id);
CREATE INDEX idx_itinerary_carrier_price ON itinerary (carrier, final_price, id);
CREATE INDEX idx_itinerary_price ON itinerary (final_price, id);

CREATE TABLE ingestion_run (
    id            BIGSERIAL    PRIMARY KEY,
    ingestion_id  VARCHAR(36)  NOT NULL,
    finished_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    report        JSONB        NOT NULL
);
