-- Incubify schema (PostgreSQL 14+). Flyway runs this once; never edit it after it has been applied,
-- add a new V<n>__*.sql file instead.

CREATE TABLE users (
    id              uuid PRIMARY KEY,
    name            varchar(120) NOT NULL,
    email           varchar(254) NOT NULL,
    password        varchar(100) NOT NULL,            -- BCrypt hash, never the plain password
    role            varchar(20)  NOT NULL,
    status          boolean      NOT NULL DEFAULT TRUE,  -- TRUE = active account
    phone           varchar(30),
    profile_picture text,
    created_at      timestamp    NOT NULL,
    updated_at      timestamp    NOT NULL,
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT chk_users_role CHECK (role IN ('CLIENT', 'PARTNER', 'ADMIN'))
);
CREATE INDEX idx_users_role ON users (role);

CREATE TABLE centers (
    id                  uuid PRIMARY KEY,
    owner_id            uuid          NOT NULL REFERENCES users (id),
    name                varchar(200)  NOT NULL,
    description         text,
    main_image          text,
    address             varchar(500),
    latitude            double precision,
    longitude           double precision,
    owner_name          varchar(120),
    owner_phone         varchar(30),
    monthly_price       numeric(12,2),
    yearly_price        numeric(12,2),
    seating_capacity    integer,
    area_square_feet    double precision,
    duration            varchar(50),
    internet_wifi       boolean       NOT NULL DEFAULT FALSE,
    meeting_rooms       boolean       NOT NULL DEFAULT FALSE,
    labs_infrastructure boolean       NOT NULL DEFAULT FALSE,
    rating              double precision NOT NULL DEFAULT 0,
    total_reviews       integer       NOT NULL DEFAULT 0,
    status              varchar(20)   NOT NULL,
    availability_status varchar(20)   NOT NULL,
    created_at          timestamp     NOT NULL,
    updated_at          timestamp     NOT NULL,
    CONSTRAINT chk_centers_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    CONSTRAINT chk_centers_availability CHECK (availability_status IN ('AVAILABLE', 'OCCUPIED')),
    CONSTRAINT chk_centers_prices CHECK (
        (monthly_price IS NULL OR monthly_price >= 0) AND (yearly_price IS NULL OR yearly_price >= 0))
);
CREATE INDEX idx_centers_owner ON centers (owner_id);
CREATE INDEX idx_centers_status_availability ON centers (status, availability_status);
CREATE INDEX idx_centers_monthly_price ON centers (monthly_price);

-- Ordered list of gallery images (one row per image)
CREATE TABLE center_images (
    center_id  uuid    NOT NULL REFERENCES centers (id) ON DELETE CASCADE,
    sort_order integer NOT NULL,
    image_url  text    NOT NULL,
    PRIMARY KEY (center_id, sort_order)
);

CREATE TABLE center_verification_documents (
    center_id    uuid    NOT NULL REFERENCES centers (id) ON DELETE CASCADE,
    sort_order   integer NOT NULL,
    document_url text    NOT NULL,
    PRIMARY KEY (center_id, sort_order)
);

-- A client's application to join a center (partner approves it before booking is possible)
CREATE TABLE center_requests (
    id                      uuid PRIMARY KEY,
    center_id               uuid         NOT NULL REFERENCES centers (id) ON DELETE CASCADE,
    client_id               uuid         NOT NULL REFERENCES users (id),
    note                    text,
    status                  varchar(20)  NOT NULL,
    startup_name            varchar(200),
    industry                varchar(100),
    startup_description     text,
    team_size               integer,
    seats_required          integer,
    duration                varchar(20)  NOT NULL,
    preferred_joining_date  date,
    additional_requirements text,
    created_at              timestamp    NOT NULL,
    updated_at              timestamp    NOT NULL,
    CONSTRAINT chk_requests_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED')),
    CONSTRAINT chk_requests_duration CHECK (duration IN ('MONTHLY', 'QUARTERLY', 'HALF_YEARLY', 'YEARLY'))
);
CREATE INDEX idx_requests_center ON center_requests (center_id);
CREATE INDEX idx_requests_client ON center_requests (client_id);
CREATE INDEX idx_requests_status ON center_requests (status);
-- Race-proof rule: a client can have only one open (pending/approved) request per center
CREATE UNIQUE INDEX uq_requests_open_per_client_center
    ON center_requests (client_id, center_id) WHERE status IN ('PENDING', 'APPROVED');

CREATE TABLE bookings (
    id             uuid PRIMARY KEY,
    center_id      uuid          NOT NULL REFERENCES centers (id),   -- no cascade: bookings are business records
    client_id      uuid          NOT NULL REFERENCES users (id),
    plan           varchar(20)   NOT NULL,
    start_date     date          NOT NULL,
    end_date       date          NOT NULL,
    duration_days  integer       NOT NULL,
    seats          integer       NOT NULL,
    total_price    numeric(12,2) NOT NULL,
    status         varchar(20)   NOT NULL,
    payment_id     varchar(100),      -- legacy dummy reference, replaced by the payments table in Phase 2
    payment_status varchar(30),
    created_at     timestamp     NOT NULL,
    updated_at     timestamp     NOT NULL,
    CONSTRAINT chk_bookings_status CHECK (status IN ('PENDING', 'CONFIRMED', 'CANCELLED', 'COMPLETED', 'REJECTED')),
    CONSTRAINT chk_bookings_plan CHECK (plan IN ('MONTHLY', 'QUARTERLY', 'HALF_YEARLY', 'YEARLY')),
    CONSTRAINT chk_bookings_dates CHECK (end_date > start_date),
    CONSTRAINT chk_bookings_seats CHECK (seats >= 1),
    CONSTRAINT chk_bookings_price CHECK (total_price >= 0)
);
CREATE INDEX idx_bookings_client ON bookings (client_id);
CREATE INDEX idx_bookings_center_dates ON bookings (center_id, start_date, end_date);
CREATE INDEX idx_bookings_status ON bookings (status);

CREATE TABLE reviews (
    id         uuid PRIMARY KEY,
    center_id  uuid             NOT NULL REFERENCES centers (id) ON DELETE CASCADE,
    client_id  uuid             NOT NULL REFERENCES users (id),
    rating     double precision NOT NULL,
    comment    text,
    created_at timestamp        NOT NULL,
    updated_at timestamp        NOT NULL,
    CONSTRAINT chk_reviews_rating CHECK (rating >= 1 AND rating <= 5),
    CONSTRAINT uq_reviews_center_client UNIQUE (center_id, client_id)
);
CREATE INDEX idx_reviews_center ON reviews (center_id);

CREATE TABLE amenities (
    id          uuid PRIMARY KEY,
    name        varchar(100) NOT NULL,
    icon        varchar(100),
    description text,
    created_at  timestamp NOT NULL,
    updated_at  timestamp NOT NULL,
    CONSTRAINT uq_amenities_name UNIQUE (name)
);

CREATE TABLE categories (
    id          uuid PRIMARY KEY,
    name        varchar(100) NOT NULL,
    description text,
    icon        varchar(100),
    created_at  timestamp NOT NULL,
    updated_at  timestamp NOT NULL,
    CONSTRAINT uq_categories_name UNIQUE (name)
);

CREATE TABLE locations (
    id         uuid PRIMARY KEY,
    city       varchar(100) NOT NULL,
    state      varchar(100),
    country    varchar(100),
    latitude   double precision,
    longitude  double precision,
    created_at timestamp NOT NULL,
    updated_at timestamp NOT NULL
);
CREATE INDEX idx_locations_city ON locations (lower(city));

-- Locality data per center. Small string arrays kept together as JSONB (rebuilt in Phase 3 with live map data).
CREATE TABLE locality_intelligence (
    id                      uuid PRIMARY KEY,
    center_id               uuid NOT NULL REFERENCES centers (id) ON DELETE CASCADE,
    safety_score            double precision,
    connectivity_score      double precision,
    infrastructure_score    double precision,
    nearby_metro            jsonb NOT NULL DEFAULT '[]'::jsonb,
    nearby_bus_stand        jsonb NOT NULL DEFAULT '[]'::jsonb,
    nearby_railway_station  jsonb NOT NULL DEFAULT '[]'::jsonb,
    nearby_airport          jsonb NOT NULL DEFAULT '[]'::jsonb,
    nearby_hospitals        jsonb NOT NULL DEFAULT '[]'::jsonb,
    nearby_restaurants      jsonb NOT NULL DEFAULT '[]'::jsonb,
    nearby_banks            jsonb NOT NULL DEFAULT '[]'::jsonb,
    nearby_hotels           jsonb NOT NULL DEFAULT '[]'::jsonb,
    nearby_parking          jsonb NOT NULL DEFAULT '[]'::jsonb,
    nearby_cafes            jsonb NOT NULL DEFAULT '[]'::jsonb,
    created_at              timestamp NOT NULL,
    updated_at              timestamp NOT NULL,
    CONSTRAINT uq_locality_center UNIQUE (center_id)
);
