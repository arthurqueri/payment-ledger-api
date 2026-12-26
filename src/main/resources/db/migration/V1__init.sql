CREATE TABLE accounts (
    id          UUID PRIMARY KEY,
    owner_name  VARCHAR(120) NOT NULL,
    currency    VARCHAR(3)   NOT NULL,
    created_at  TIMESTAMP    NOT NULL
);

CREATE TABLE transfers (
    id                        UUID PRIMARY KEY,
    source_account_id         UUID        NOT NULL REFERENCES accounts (id),
    destination_account_id    UUID        NOT NULL REFERENCES accounts (id),
    amount_cents              BIGINT      NOT NULL CHECK (amount_cents > 0),
    description               VARCHAR(255),
    idempotency_key           VARCHAR(128) NOT NULL UNIQUE,
    request_hash              VARCHAR(64)  NOT NULL,
    source_balance_after      BIGINT      NOT NULL,
    destination_balance_after BIGINT      NOT NULL,
    created_at                TIMESTAMP   NOT NULL,
    CHECK (source_account_id <> destination_account_id)
);

CREATE TABLE ledger_entries (
    id            UUID PRIMARY KEY,
    account_id    UUID        NOT NULL REFERENCES accounts (id),
    transfer_id   UUID        REFERENCES transfers (id),
    entry_type    VARCHAR(20) NOT NULL,
    amount_cents  BIGINT      NOT NULL CHECK (amount_cents <> 0),
    description   VARCHAR(255),
    created_at    TIMESTAMP   NOT NULL
);

CREATE INDEX idx_ledger_entries_account_created
    ON ledger_entries (account_id, created_at DESC);

CREATE INDEX idx_ledger_entries_transfer
    ON ledger_entries (transfer_id);
