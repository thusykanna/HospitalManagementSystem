CREATE TABLE users (
    id UUID PRIMARY KEY,
    email VARCHAR(254) NOT NULL,
    password_hash TEXT NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT users_email_not_blank
        CHECK (btrim(email) <> ''),

    CONSTRAINT users_display_name_not_blank
        CHECK (btrim(display_name) <> ''),

    CONSTRAINT users_password_hash_not_blank
        CHECK (btrim(password_hash) <> '')
);

CREATE UNIQUE INDEX users_email_normalized_unique
    ON users (lower(btrim(email)));

CREATE TABLE patient_accounts (
    user_id UUID PRIMARY KEY REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);