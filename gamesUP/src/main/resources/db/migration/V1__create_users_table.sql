CREATE TABLE users (
    id         VARCHAR(255)            NOT NULL,
    created_at DATETIME(6)             NOT NULL,
    email      VARCHAR(150)            NOT NULL,
    first_name VARCHAR(100)            NOT NULL,
    last_name  VARCHAR(100)            NOT NULL,
    password   VARCHAR(255)            NOT NULL,
    phone      VARCHAR(20),
    role       ENUM ('ADMIN', 'CLIENT') NOT NULL,
    updated_at DATETIME(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email)
);
