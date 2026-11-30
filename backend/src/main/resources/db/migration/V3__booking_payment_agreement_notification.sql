-- Phase 2: availability holds, payments, agreements, notifications.

-- ---- center_requests: a request that became a booking is CONVERTED (was wrongly CANCELLED) ----
ALTER TABLE center_requests DROP CONSTRAINT chk_requests_status;
ALTER TABLE center_requests ADD CONSTRAINT chk_requests_status
    CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED', 'CONVERTED'));

-- ---- bookings ----
ALTER TABLE bookings ADD COLUMN request_id      uuid REFERENCES center_requests (id) ON DELETE SET NULL;
ALTER TABLE bookings ADD COLUMN hold_expires_at timestamp;      -- a PENDING booking holds the dates until then
ALTER TABLE bookings DROP COLUMN payment_id;                    -- replaced by the payments table

UPDATE bookings SET payment_status = CASE WHEN status IN ('CONFIRMED', 'COMPLETED') THEN 'PAID' ELSE 'UNPAID' END;
ALTER TABLE bookings ALTER COLUMN payment_status SET DEFAULT 'UNPAID';
ALTER TABLE bookings ALTER COLUMN payment_status SET NOT NULL;
ALTER TABLE bookings ADD CONSTRAINT chk_bookings_payment_status CHECK (payment_status IN ('UNPAID', 'PAID', 'FAILED'));

ALTER TABLE bookings DROP CONSTRAINT chk_bookings_status;
ALTER TABLE bookings ADD CONSTRAINT chk_bookings_status
    CHECK (status IN ('PENDING', 'CONFIRMED', 'CANCELLED', 'COMPLETED', 'REJECTED', 'EXPIRED'));
CREATE INDEX idx_bookings_request ON bookings (request_id);
CREATE INDEX idx_bookings_hold ON bookings (hold_expires_at) WHERE status = 'PENDING';

-- ---- payments: one row per payment attempt ----
CREATE TABLE payments (
    id                 uuid PRIMARY KEY,
    booking_id         uuid          NOT NULL REFERENCES bookings (id),
    amount             numeric(12,2) NOT NULL,
    currency           varchar(3)    NOT NULL DEFAULT 'INR',
    provider           varchar(20)   NOT NULL,                 -- DUMMY now; RAZORPAY possible later
    status             varchar(20)   NOT NULL,
    order_ref          varchar(60)   NOT NULL,                 -- our order id given to the gateway
    gateway_payment_id varchar(60),
    card_brand         varchar(20),
    card_last4         varchar(4),                             -- only the last 4 digits are ever stored
    failure_reason     varchar(200),
    paid_at            timestamp,
    created_at         timestamp     NOT NULL,
    updated_at         timestamp     NOT NULL,
    CONSTRAINT uq_payments_order_ref UNIQUE (order_ref),
    CONSTRAINT chk_payments_status CHECK (status IN ('CREATED', 'SUCCESS', 'FAILED')),
    CONSTRAINT chk_payments_amount CHECK (amount >= 0)
);
CREATE INDEX idx_payments_booking ON payments (booking_id);
-- A booking can never be paid twice
CREATE UNIQUE INDEX uq_payments_one_success_per_booking ON payments (booking_id) WHERE status = 'SUCCESS';

-- ---- agreements: created automatically after a verified payment ----
CREATE TABLE agreements (
    id                 uuid PRIMARY KEY,
    booking_id         uuid         NOT NULL REFERENCES bookings (id),
    agreement_number   varchar(40)  NOT NULL,
    terms_text         text         NOT NULL,                  -- snapshot of the terms the client accepted
    client_accepted_at timestamp    NOT NULL,
    created_at         timestamp    NOT NULL,
    updated_at         timestamp    NOT NULL,
    CONSTRAINT uq_agreements_booking UNIQUE (booking_id),
    CONSTRAINT uq_agreements_number UNIQUE (agreement_number)
);

-- ---- notifications (in-app; e-mail is sent in addition when enabled) ----
CREATE TABLE notifications (
    id         uuid PRIMARY KEY,
    user_id    uuid          NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type       varchar(40)   NOT NULL,
    title      varchar(150)  NOT NULL,
    message    varchar(1000) NOT NULL,
    link       varchar(300),
    is_read    boolean       NOT NULL DEFAULT FALSE,
    created_at timestamp     NOT NULL,
    updated_at timestamp     NOT NULL
);
CREATE INDEX idx_notifications_user_created ON notifications (user_id, created_at DESC);
CREATE INDEX idx_notifications_user_unread ON notifications (user_id) WHERE is_read = FALSE;
