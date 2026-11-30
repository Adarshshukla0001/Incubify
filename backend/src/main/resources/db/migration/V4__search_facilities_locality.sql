-- Phase 3: facilities (amenities per center), search indexes, and live locality data from OpenStreetMap.

-- ---- facilities: which amenities each center offers ----
CREATE TABLE center_amenities (
    center_id  uuid NOT NULL REFERENCES centers (id) ON DELETE CASCADE,
    amenity_id uuid NOT NULL REFERENCES amenities (id) ON DELETE CASCADE,
    PRIMARY KEY (center_id, amenity_id)
);
CREATE INDEX idx_center_amenities_amenity ON center_amenities (amenity_id);

-- the three old yes/no flags become real facilities, so existing centers show up in facility filters
INSERT INTO center_amenities (center_id, amenity_id)
SELECT c.id, a.id FROM centers c JOIN amenities a ON a.name = 'High-speed Wi-Fi'      WHERE c.internet_wifi
UNION
SELECT c.id, a.id FROM centers c JOIN amenities a ON a.name = 'Meeting Rooms'         WHERE c.meeting_rooms
UNION
SELECT c.id, a.id FROM centers c JOIN amenities a ON a.name = 'Labs & Prototyping'    WHERE c.labs_infrastructure;

-- ---- search: indexes for the filters/sorts used by GET /api/centers/search ----
CREATE INDEX idx_centers_rating   ON centers (rating);
CREATE INDEX idx_centers_capacity ON centers (seating_capacity);

-- ---- locality: manual JSON lists are replaced by cached OpenStreetMap (Overpass) results ----
DELETE FROM locality_intelligence;
ALTER TABLE locality_intelligence
    DROP COLUMN safety_score,
    DROP COLUMN nearby_metro,
    DROP COLUMN nearby_bus_stand,
    DROP COLUMN nearby_railway_station,
    DROP COLUMN nearby_airport,
    DROP COLUMN nearby_hospitals,
    DROP COLUMN nearby_restaurants,
    DROP COLUMN nearby_banks,
    DROP COLUMN nearby_hotels,
    DROP COLUMN nearby_parking,
    DROP COLUMN nearby_cafes;
ALTER TABLE locality_intelligence ADD COLUMN overall_score double precision;
ALTER TABLE locality_intelligence ADD COLUMN source varchar(20) NOT NULL DEFAULT 'OSM';
ALTER TABLE locality_intelligence ADD COLUMN fetched_at timestamp NOT NULL DEFAULT now();

CREATE TABLE nearby_places (
    id          uuid PRIMARY KEY,
    locality_id uuid         NOT NULL REFERENCES locality_intelligence (id) ON DELETE CASCADE,
    category    varchar(30)  NOT NULL,
    name        varchar(200),
    latitude    double precision NOT NULL,
    longitude   double precision NOT NULL,
    distance_m  integer      NOT NULL,
    created_at  timestamp    NOT NULL,
    updated_at  timestamp    NOT NULL
);
CREATE INDEX idx_nearby_places_locality ON nearby_places (locality_id, category);
