CREATE TABLE dealer (
    id                   BIGSERIAL PRIMARY KEY,
    name                 VARCHAR(200) NOT NULL,
    city                 VARCHAR(100) NOT NULL,
    trustmark_certified  BOOLEAN      NOT NULL DEFAULT FALSE,
    open_complaints      INT          NOT NULL DEFAULT 0 CHECK (open_complaints >= 0),
    pending_rc_transfers INT          NOT NULL DEFAULT 0 CHECK (pending_rc_transfers >= 0),
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE listing (
    id                        BIGSERIAL PRIMARY KEY,
    dealer_id                 BIGINT       NOT NULL REFERENCES dealer (id),
    make                      VARCHAR(60)  NOT NULL,
    model                     VARCHAR(120) NOT NULL,
    model_key                 VARCHAR(120) NOT NULL,
    manufacture_year          INT          NOT NULL,
    km_driven                 BIGINT       NOT NULL CHECK (km_driven >= 0),
    fuel                      VARCHAR(20)  NOT NULL,
    transmission              VARCHAR(20)  NOT NULL,
    owners                    VARCHAR(20)  NOT NULL,
    asking_price              BIGINT       NOT NULL CHECK (asking_price > 0),
    registration_number       VARCHAR(20),
    rc_available              BOOLEAN      NOT NULL,
    insurance_valid_until     DATE,
    service_history_available BOOLEAN      NOT NULL,
    status                    VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    trust_score               INT          NOT NULL,
    trust_band                VARCHAR(20)  NOT NULL,
    created_at                TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Duplicate lookups only ever look at active listings.
CREATE INDEX listing_active_registration_idx ON listing (registration_number) WHERE status = 'ACTIVE';
CREATE INDEX listing_active_fingerprint_idx
    ON listing (model_key, manufacture_year, fuel, transmission, km_driven) WHERE status = 'ACTIVE';
CREATE INDEX listing_dealer_band_idx ON listing (dealer_id, trust_band);
CREATE INDEX listing_band_created_idx ON listing (trust_band, created_at DESC) WHERE status = 'ACTIVE';

CREATE TABLE trust_report (
    id          BIGSERIAL PRIMARY KEY,
    listing_id  BIGINT      NOT NULL REFERENCES listing (id),
    score       INT         NOT NULL,
    band        VARCHAR(20) NOT NULL,
    fair_price  BIGINT,
    findings    JSONB       NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX trust_report_listing_idx ON trust_report (listing_id, created_at DESC);
