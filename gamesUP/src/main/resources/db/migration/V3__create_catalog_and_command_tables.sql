-- Catalog (categories, publishers, games, editions, authors, stocks), notes and commands

CREATE TABLE categories (
    id          VARCHAR(255) NOT NULL,
    name        VARCHAR(100) NOT NULL,
    description VARCHAR(500) NOT NULL,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_categories_name UNIQUE (name)
);

CREATE TABLE publishers (
    id           VARCHAR(255) NOT NULL,
    name         VARCHAR(150) NOT NULL,
    siret_number VARCHAR(50)  NOT NULL,
    created_at   DATETIME(6)  NOT NULL,
    updated_at   DATETIME(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_publishers_name UNIQUE (name),
    CONSTRAINT uk_publishers_siret_number UNIQUE (siret_number)
);

CREATE TABLE games (
    id          VARCHAR(255) NOT NULL,
    name        VARCHAR(150) NOT NULL,
    category_id VARCHAR(255) NOT NULL,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_games_category FOREIGN KEY (category_id) REFERENCES categories (id)
);

CREATE TABLE editions (
    id           VARCHAR(255)   NOT NULL,
    language     VARCHAR(50)    NOT NULL,
    price        DECIMAL(10, 2) NOT NULL,
    price_unit   ENUM ('EUROS', 'DOLLARS', 'YUAN') NOT NULL DEFAULT 'EUROS',
    ean         VARCHAR(17)    NOT NULL,
    game_id      VARCHAR(255)   NOT NULL,
    publisher_id VARCHAR(255)   NOT NULL,
    created_at   DATETIME(6)    NOT NULL,
    updated_at   DATETIME(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_editions_ean UNIQUE (ean),
    CONSTRAINT fk_editions_game FOREIGN KEY (game_id) REFERENCES games (id) ON DELETE CASCADE,
    CONSTRAINT fk_editions_publisher FOREIGN KEY (publisher_id) REFERENCES publishers (id)
);

CREATE TABLE authors (
    id         VARCHAR(255) NOT NULL,
    name       VARCHAR(150) NOT NULL,
    created_at DATETIME(6)  NOT NULL,
    updated_at DATETIME(6),
    PRIMARY KEY (id)
);

CREATE TABLE author_games (
    author_id VARCHAR(255) NOT NULL,
    game_id   VARCHAR(255) NOT NULL,
    PRIMARY KEY (author_id, game_id),
    CONSTRAINT fk_author_games_author FOREIGN KEY (author_id) REFERENCES authors (id) ON DELETE CASCADE,
    CONSTRAINT fk_author_games_game FOREIGN KEY (game_id) REFERENCES games (id) ON DELETE CASCADE
);

-- Shared primary key with editions (@MapsId in Stock): edition_id is both the primary key
-- and the foreign key, so an edition has at most one stock without an extra UNIQUE column
CREATE TABLE stocks (
    edition_id VARCHAR(255)                      NOT NULL,
    quantity   INT                               NOT NULL DEFAULT 0,
    status     ENUM ('AVAILABLE', 'UNAVAILABLE') NOT NULL DEFAULT 'UNAVAILABLE',
    created_at DATETIME(6)                       NOT NULL,
    updated_at DATETIME(6),
    PRIMARY KEY (edition_id),
    CONSTRAINT fk_stocks_edition FOREIGN KEY (edition_id) REFERENCES editions (id) ON DELETE CASCADE,
    CONSTRAINT ck_stocks_quantity CHECK (quantity >= 0)
);

CREATE TABLE notes (
    id         VARCHAR(255)  NOT NULL,
    content    VARCHAR(2000) NOT NULL,
    user_id    VARCHAR(255)  NOT NULL,
    game_id    VARCHAR(255)  NOT NULL,
    created_at DATETIME(6)   NOT NULL,
    updated_at DATETIME(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_notes_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_notes_game FOREIGN KEY (game_id) REFERENCES games (id) ON DELETE CASCADE
);

CREATE TABLE commands (
    id         VARCHAR(255) NOT NULL,
    paid       BIT(1)       NOT NULL DEFAULT 0,
    delivered  BIT(1)       NOT NULL DEFAULT 0,
    archived   BIT(1)       NOT NULL DEFAULT 0,
    user_id    VARCHAR(255) NOT NULL,
    created_at DATETIME(6)  NOT NULL,
    updated_at DATETIME(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_commands_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE command_lines (
    id         VARCHAR(255)   NOT NULL,
    quantity   INT            NOT NULL DEFAULT 0,
    unit_price DECIMAL(10, 2) NOT NULL,
    command_id VARCHAR(255)   NOT NULL,
    edition_id VARCHAR(255)   NOT NULL,
    created_at DATETIME(6)    NOT NULL,
    updated_at DATETIME(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_command_lines_command FOREIGN KEY (command_id) REFERENCES commands (id) ON DELETE CASCADE,
    CONSTRAINT fk_command_lines_edition FOREIGN KEY (edition_id) REFERENCES editions (id),
    CONSTRAINT ck_command_lines_quantity CHECK (quantity >= 0)
);
