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
