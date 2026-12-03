-- One row per provider: the markup its stored prices were computed with.
-- Unscaled NUMERIC so a value such as 12.345 is stored and read back exactly.
CREATE TABLE applied_markup (
    provider          VARCHAR(16)  PRIMARY KEY,
    markup_percentage NUMERIC      NOT NULL,
    applied_at        TIMESTAMPTZ  NOT NULL
);
