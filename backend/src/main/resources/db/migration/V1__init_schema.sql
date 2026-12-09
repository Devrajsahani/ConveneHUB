-- ConveneHub Ticketing API - Initial PostgreSQL Schema

CREATE TABLE users (
    id              UUID PRIMARY KEY,
    full_name       VARCHAR(150) NOT NULL,
    email           VARCHAR(255) NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    role            VARCHAR(32)  NOT NULL DEFAULT 'attendee',
    tenant_id       VARCHAR(100),
    campus_id       VARCHAR(100),
    phone           VARCHAR(40),
    city            VARCHAR(120),
    email_verified  BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_users_role CHECK (role IN ('admin', 'organizer', 'promoter', 'attendee'))
);

CREATE TABLE events (
    id                  UUID PRIMARY KEY,
    tenant_id           VARCHAR(100) NOT NULL DEFAULT 'default-tenant',
    campus_id           VARCHAR(100),
    organizer_id        UUID         NOT NULL REFERENCES users(id),
    title               VARCHAR(200) NOT NULL,
    description         TEXT,
    venue               VARCHAR(255) NOT NULL,
    city                VARCHAR(120),
    date_time           TIMESTAMPTZ  NOT NULL,
    capacity            INTEGER      NOT NULL CHECK (capacity > 0),
    remaining           INTEGER      NOT NULL CHECK (remaining >= 0),
    status              VARCHAR(32)  NOT NULL DEFAULT 'draft',
    event_image         TEXT,
    entry_instructions  TEXT,
    terms               TEXT,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_events_status CHECK (status IN ('draft', 'published', 'checkin_open', 'in_progress', 'ended'))
);

CREATE INDEX idx_events_status_city_dt ON events(status, city, date_time);
CREATE INDEX idx_events_organizer ON events(organizer_id);

CREATE TABLE ticket_tiers (
    id          UUID PRIMARY KEY,
    event_id    UUID           NOT NULL REFERENCES events(id) ON DELETE CASCADE,
    name        VARCHAR(80)    NOT NULL,
    price       NUMERIC(12, 2) NOT NULL CHECK (price >= 0),
    quantity    INTEGER        NOT NULL CHECK (quantity > 0),
    sold_count  INTEGER        NOT NULL DEFAULT 0 CHECK (sold_count >= 0),
    CONSTRAINT uq_ticket_tiers_event_name UNIQUE (event_id, name)
);

CREATE INDEX idx_ticket_tiers_event ON ticket_tiers(event_id);

CREATE TABLE bookings (
    id              UUID PRIMARY KEY,
    event_id        UUID           NOT NULL REFERENCES events(id),
    attendee_id     UUID           NOT NULL REFERENCES users(id),
    tier_name       VARCHAR(80)    NOT NULL,
    ticket_price    NUMERIC(12, 2) NOT NULL CHECK (ticket_price >= 0),
    tickets_count   INTEGER        NOT NULL CHECK (tickets_count > 0),
    amount          NUMERIC(12, 2) NOT NULL CHECK (amount >= 0),
    booking_code    VARCHAR(32)    NOT NULL UNIQUE,
    booking_status  VARCHAR(32)    NOT NULL DEFAULT 'confirmed',
    payment_status  VARCHAR(32)    NOT NULL DEFAULT 'paid',
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_bookings_status CHECK (booking_status IN ('confirmed', 'cancelled')),
    CONSTRAINT chk_bookings_payment CHECK (payment_status IN ('pending', 'paid', 'failed', 'refunded'))
);

CREATE INDEX idx_bookings_attendee ON bookings(attendee_id, created_at DESC);
CREATE INDEX idx_bookings_event ON bookings(event_id);

CREATE TABLE tickets (
    id              UUID PRIMARY KEY,
    booking_id      UUID           NOT NULL REFERENCES bookings(id) ON DELETE CASCADE,
    event_id        UUID           NOT NULL REFERENCES events(id),
    attendee_id     UUID           NOT NULL REFERENCES users(id),
    tier_name       VARCHAR(80),
    price           NUMERIC(12, 2) CHECK (price >= 0),
    qr_payload      TEXT           NOT NULL,
    check_in_status VARCHAR(32)    NOT NULL DEFAULT 'pending',
    checked_in_at   TIMESTAMPTZ,
    checked_in_by   UUID           REFERENCES users(id),
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_tickets_checkin_status CHECK (check_in_status IN ('pending', 'checked_in'))
);

CREATE INDEX idx_tickets_booking ON tickets(booking_id);
CREATE INDEX idx_tickets_event ON tickets(event_id);

CREATE TABLE check_ins (
    id              UUID PRIMARY KEY,
    ticket_id       UUID        NOT NULL UNIQUE REFERENCES tickets(id) ON DELETE CASCADE,
    event_id        UUID        NOT NULL REFERENCES events(id),
    booking_id      UUID        NOT NULL REFERENCES bookings(id),
    attendee_id     UUID        NOT NULL REFERENCES users(id),
    scanned_by      UUID        NOT NULL REFERENCES users(id),
    method          VARCHAR(16) NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_checkins_method CHECK (method IN ('qr', 'manual'))
);

CREATE INDEX idx_checkins_event ON check_ins(event_id, created_at DESC);
