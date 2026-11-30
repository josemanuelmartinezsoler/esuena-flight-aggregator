CREATE TABLE ingestion_run (
    id            BIGSERIAL    PRIMARY KEY,
    ingestion_id  VARCHAR(36)  NOT NULL,
    finished_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    report        JSONB        NOT NULL
);
