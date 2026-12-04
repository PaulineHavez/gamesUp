-- Refresh tokens: only the SHA-256 hash is stored, never the clear token
CREATE TABLE refresh_tokens (
    id         VARCHAR(255) NOT NULL,
    token_hash VARCHAR(64)  NOT NULL,
    user_id    VARCHAR(255) NOT NULL,
    expires_at DATETIME(6)  NOT NULL,
    revoked    BIT(1)       NOT NULL DEFAULT 0,
    created_at DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_refresh_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);
