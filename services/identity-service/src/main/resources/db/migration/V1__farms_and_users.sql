CREATE TABLE farms (
    id         uuid        PRIMARY KEY,
    name       text        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);

-- Version 1 has one farm and no screen for adding more.
INSERT INTO farms (id, name) VALUES ('0f5a7c1e-3b52-4c1d-9a64-6d1f0e8b2a01', 'FarmSight Farm');

CREATE TABLE users (
    id                  uuid        PRIMARY KEY,
    farm_id             uuid        NOT NULL REFERENCES farms,
    username            text        NOT NULL UNIQUE CHECK (username = lower(username)),
    full_name           text        NOT NULL,
    email               text        NOT NULL UNIQUE CHECK (email = lower(email)),
    phone               text        NOT NULL,
    password_hash       text        NOT NULL,
    -- Goes up when the password changes. Tokens carry it, so older ones stop working.
    password_version    integer     NOT NULL DEFAULT 1,
    -- Nobody can apply to be a Super Admin, so that role is missing here. Empty for the first
    -- Super Admin, who is created during setup.
    requested_role      text        CHECK (requested_role IN ('OWNER', 'MANAGER', 'INVESTOR', 'STAFF')),
    role                text        CHECK (role IN ('SUPER_ADMIN', 'OWNER', 'MANAGER', 'INVESTOR', 'STAFF')),
    status              text        NOT NULL CHECK (status IN ('PENDING', 'ACTIVE', 'REJECTED', 'BLOCKED')),
    decided_by          uuid        REFERENCES users,
    decided_at          timestamptz,
    photo_path          text,
    created_at          timestamptz NOT NULL DEFAULT now(),
    -- A user has a role only after approval.
    CHECK ((role IS NOT NULL) = (status IN ('ACTIVE', 'BLOCKED')))
);

CREATE INDEX users_by_farm ON users (farm_id, status);

CREATE TABLE password_reset_codes (
    id              uuid        PRIMARY KEY,
    user_id         uuid        NOT NULL REFERENCES users ON DELETE CASCADE,
    code_hash       text        NOT NULL,
    expires_at      timestamptz NOT NULL,
    failed_attempts integer     NOT NULL DEFAULT 0,
    used_at         timestamptz,
    created_at      timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX password_reset_codes_by_user ON password_reset_codes (user_id, created_at DESC);
