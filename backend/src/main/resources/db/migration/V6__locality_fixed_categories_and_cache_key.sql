-- Locality v2: a fixed set of important places (nearest one, however far) and a cache that knows WHICH location it was built for.

-- the cached rows hold the old category set (BANK_ATM, radius-limited): they are only a cache, so drop them
DELETE FROM locality_intelligence;       -- nearby_places rows go with them (ON DELETE CASCADE)

ALTER TABLE locality_intelligence ADD COLUMN latitude     double precision;   -- the center position this data was fetched for
ALTER TABLE locality_intelligence ADD COLUMN longitude    double precision;
ALTER TABLE locality_intelligence ADD COLUMN data_version integer NOT NULL DEFAULT 2;   -- bump in code to force a refresh
