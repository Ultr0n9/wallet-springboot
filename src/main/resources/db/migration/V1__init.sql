CREATE TABLE accounts (
    id         VARCHAR(36)  NOT NULL,
    owner      VARCHAR(255) NOT NULL,
    balance    BIGINT       NOT NULL DEFAULT 0,          -- paise
    created_at DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT chk_accounts_balance_non_negative CHECK (balance >= 0)   -- last line of defence
) ENGINE = InnoDB;

CREATE TABLE ledger_entries (
    id              VARCHAR(36) NOT NULL,
    type            VARCHAR(16) NOT NULL,                -- DEPOSIT | TRANSFER
    from_account_id VARCHAR(36) NULL,
    to_account_id   VARCHAR(36) NOT NULL,
    amount          BIGINT      NOT NULL,
    created_at      DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT chk_ledger_amount_positive CHECK (amount > 0),
    CONSTRAINT fk_ledger_from FOREIGN KEY (from_account_id) REFERENCES accounts (id),
    CONSTRAINT fk_ledger_to   FOREIGN KEY (to_account_id)   REFERENCES accounts (id),
    INDEX idx_ledger_from (from_account_id),
    INDEX idx_ledger_to (to_account_id)
) ENGINE = InnoDB;

CREATE TABLE idempotency_keys (
    idem_key      VARCHAR(128) NOT NULL,
    request_hash  VARCHAR(64)  NOT NULL,
    response_json TEXT         NOT NULL,
    created_at    DATETIME(6)  NOT NULL,
    PRIMARY KEY (idem_key)
) ENGINE = InnoDB;
