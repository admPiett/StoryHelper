-- PostgreSQL schema for Story Helper
-- Run this once to set up the database before starting the application.
-- Requires an existing database and user (see application-postgres.yml).

-- -----------------------------------------------------------------------
-- Tables
-- -----------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS series (
    id          BIGSERIAL PRIMARY KEY,
    title       VARCHAR(255) NOT NULL,
    description TEXT,
    is_deleted  BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at  TIMESTAMP,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS characters (
    id          BIGSERIAL PRIMARY KEY,
    series_id   BIGINT NOT NULL,
    first_name  VARCHAR(100),
    middle_name VARCHAR(100),
    last_name   VARCHAR(100),
    title       VARCHAR(50),
    age         INT,
    biography   TEXT,
    height      VARCHAR(50),
    weight      VARCHAR(50),
    gender      VARCHAR(50),
    eye_color   VARCHAR(50),
    hair_color  VARCHAR(50),
    CONSTRAINT fk_character_series FOREIGN KEY (series_id) REFERENCES series(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS books (
    id          BIGSERIAL PRIMARY KEY,
    series_id   BIGINT NOT NULL,
    title       VARCHAR(255) NOT NULL,
    description TEXT,
    order_number INT NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_book_series FOREIGN KEY (series_id) REFERENCES series(id) ON DELETE CASCADE,
    CONSTRAINT uk_book_series_order UNIQUE (series_id, order_number)
);

CREATE TABLE IF NOT EXISTS chapters (
    id          BIGSERIAL PRIMARY KEY,
    book_id     BIGINT NOT NULL,
    title       VARCHAR(255) NOT NULL,
    description TEXT,
    order_number INT NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_chapter_book FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE,
    CONSTRAINT uk_chapter_book_order UNIQUE (book_id, order_number)
);

CREATE TABLE IF NOT EXISTS character_books (
    id          BIGSERIAL PRIMARY KEY,
    character_id BIGINT NOT NULL,
    book_id     BIGINT NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cb_character FOREIGN KEY (character_id) REFERENCES characters(id) ON DELETE CASCADE,
    CONSTRAINT fk_cb_book FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE,
    CONSTRAINT uk_character_book UNIQUE (character_id, book_id)
);

CREATE TABLE IF NOT EXISTS character_chapters (
    id          BIGSERIAL PRIMARY KEY,
    character_id BIGINT NOT NULL,
    chapter_id  BIGINT NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cc_character FOREIGN KEY (character_id) REFERENCES characters(id) ON DELETE CASCADE,
    CONSTRAINT fk_cc_chapter FOREIGN KEY (chapter_id) REFERENCES chapters(id) ON DELETE CASCADE,
    CONSTRAINT uk_character_chapter UNIQUE (character_id, chapter_id)
);

CREATE TABLE IF NOT EXISTS character_relationships (
    id                   BIGSERIAL PRIMARY KEY,
    source_character_id  BIGINT NOT NULL,
    target_character_id  BIGINT NOT NULL,
    relationship_type    VARCHAR(100) NOT NULL,
    CONSTRAINT fk_source FOREIGN KEY (source_character_id) REFERENCES characters(id) ON DELETE CASCADE,
    CONSTRAINT fk_target FOREIGN KEY (target_character_id) REFERENCES characters(id) ON DELETE CASCADE,
    CONSTRAINT fk_rel_both_same_series CHECK (
        (SELECT series_id FROM characters c1 WHERE c1.id = source_character_id) =
        (SELECT series_id FROM characters c2 WHERE c2.id = target_character_id)
    )
);

CREATE TABLE IF NOT EXISTS character_mentions (
    id                  BIGSERIAL PRIMARY KEY,
    source_type         VARCHAR(20) NOT NULL,
    source_id           BIGINT NOT NULL,
    target_character_id BIGINT,
    mention_text        VARCHAR(255) NOT NULL,
    start_offset        INT,
    end_offset          INT,
    created_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_mention_target_character
        FOREIGN KEY (target_character_id) REFERENCES characters(id) ON DELETE SET NULL,
    CONSTRAINT uk_mention_occurrence
        UNIQUE (source_type, source_id, target_character_id, start_offset, end_offset)
);

CREATE TABLE IF NOT EXISTS locations (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(255) NOT NULL,
    description TEXT,
    type        VARCHAR(50) NOT NULL,
    is_deleted  BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at  TIMESTAMP,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_location_name_not_blank CHECK (BTRIM(name) <> ''),
    CONSTRAINT ck_location_type CHECK (type IN ('Inn', 'House', 'Building', 'Farm', 'Town', 'City', 'Region', 'Country', 'Island', 'Mountain', 'Landmass'))
);

CREATE TABLE IF NOT EXISTS location_containment (
    id                  BIGSERIAL PRIMARY KEY,
    parent_location_id  BIGINT NOT NULL,
    child_location_id   BIGINT NOT NULL,
    created_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_location_containment_parent FOREIGN KEY (parent_location_id) REFERENCES locations(id) ON DELETE CASCADE,
    CONSTRAINT fk_location_containment_child FOREIGN KEY (child_location_id) REFERENCES locations(id) ON DELETE CASCADE,
    CONSTRAINT uk_location_containment UNIQUE (parent_location_id, child_location_id),
    CONSTRAINT ck_location_containment_not_self CHECK (parent_location_id <> child_location_id)
);

CREATE TABLE IF NOT EXISTS location_series (
    id           BIGSERIAL PRIMARY KEY,
    location_id  BIGINT NOT NULL,
    series_id    BIGINT NOT NULL,
    created_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_location_series_location FOREIGN KEY (location_id) REFERENCES locations(id) ON DELETE CASCADE,
    CONSTRAINT fk_location_series_series FOREIGN KEY (series_id) REFERENCES series(id) ON DELETE CASCADE,
    CONSTRAINT uk_location_series UNIQUE (location_id, series_id)
);

CREATE TABLE IF NOT EXISTS location_books (
    id           BIGSERIAL PRIMARY KEY,
    location_id  BIGINT NOT NULL,
    book_id      BIGINT NOT NULL,
    created_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_location_books_location FOREIGN KEY (location_id) REFERENCES locations(id) ON DELETE CASCADE,
    CONSTRAINT fk_location_books_book FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE,
    CONSTRAINT uk_location_books UNIQUE (location_id, book_id)
);

-- -----------------------------------------------------------------------
-- Indexes
-- -----------------------------------------------------------------------

CREATE INDEX IF NOT EXISTS idx_character_series ON characters(series_id);
CREATE INDEX IF NOT EXISTS idx_book_series ON books(series_id);
CREATE INDEX IF NOT EXISTS idx_chapter_book ON chapters(book_id);
CREATE INDEX IF NOT EXISTS idx_character_books_char ON character_books(character_id);
CREATE INDEX IF NOT EXISTS idx_character_books_book ON character_books(book_id);
CREATE INDEX IF NOT EXISTS idx_character_chapters_char ON character_chapters(character_id);
CREATE INDEX IF NOT EXISTS idx_character_chapters_chap ON character_chapters(chapter_id);
CREATE INDEX IF NOT EXISTS idx_cr_source ON character_relationships(source_character_id);
CREATE INDEX IF NOT EXISTS idx_cr_target ON character_relationships(target_character_id);
CREATE INDEX IF NOT EXISTS idx_mentions_source ON character_mentions(source_type, source_id);
CREATE INDEX IF NOT EXISTS idx_mentions_target ON character_mentions(target_character_id);
CREATE INDEX IF NOT EXISTS idx_locations_deleted ON locations(is_deleted);
CREATE INDEX IF NOT EXISTS idx_locations_type ON locations(type);
CREATE INDEX IF NOT EXISTS idx_location_containment_parent ON location_containment(parent_location_id);
CREATE INDEX IF NOT EXISTS idx_location_containment_child ON location_containment(child_location_id);
CREATE INDEX IF NOT EXISTS idx_location_series_location ON location_series(location_id);
CREATE INDEX IF NOT EXISTS idx_location_series_series ON location_series(series_id);
CREATE INDEX IF NOT EXISTS idx_location_books_location ON location_books(location_id);
CREATE INDEX IF NOT EXISTS idx_location_books_book ON location_books(book_id);
