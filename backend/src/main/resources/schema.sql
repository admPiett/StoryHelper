

CREATE TABLE IF NOT EXISTS series (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    title       VARCHAR(255) NOT NULL,
    description CLOB,
    is_deleted  BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at  TIMESTAMP,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS characters (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    series_id   BIGINT NOT NULL,
    first_name  VARCHAR(100),
    middle_name VARCHAR(100),
    last_name   VARCHAR(100),
    title       VARCHAR(50),
    age         INT,
    biography   CLOB,
    height      VARCHAR(50),
    weight      VARCHAR(50),
    gender      VARCHAR(50),
    eye_color   VARCHAR(50),
    hair_color  VARCHAR(50),
    CONSTRAINT fk_character_series FOREIGN KEY (series_id) REFERENCES series(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS books (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    series_id   BIGINT NOT NULL,
    title       VARCHAR(255) NOT NULL,
    description CLOB,
    order_number INT NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_book_series FOREIGN KEY (series_id) REFERENCES series(id) ON DELETE CASCADE,
    CONSTRAINT uk_book_series_order UNIQUE (series_id, order_number)
);

CREATE TABLE IF NOT EXISTS chapters (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    book_id     BIGINT NOT NULL,
    title       VARCHAR(255) NOT NULL,
    description CLOB,
    order_number INT NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_chapter_book FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE,
    CONSTRAINT uk_chapter_book_order UNIQUE (book_id, order_number)
);

CREATE TABLE IF NOT EXISTS character_books (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    character_id BIGINT NOT NULL,
    book_id     BIGINT NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cb_character FOREIGN KEY (character_id) REFERENCES characters(id) ON DELETE CASCADE,
    CONSTRAINT fk_cb_book FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE,
    CONSTRAINT uk_character_book UNIQUE (character_id, book_id)
);

CREATE TABLE IF NOT EXISTS character_chapters (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    character_id BIGINT NOT NULL,
    chapter_id  BIGINT NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cc_character FOREIGN KEY (character_id) REFERENCES characters(id) ON DELETE CASCADE,
    CONSTRAINT fk_cc_chapter FOREIGN KEY (chapter_id) REFERENCES chapters(id) ON DELETE CASCADE,
    CONSTRAINT uk_character_chapter UNIQUE (character_id, chapter_id)
);

CREATE TABLE IF NOT EXISTS character_relationships (
    id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
    source_character_id  BIGINT NOT NULL,
    target_character_id  BIGINT NOT NULL,
    relationship_type    VARCHAR(100) NOT NULL,
    CONSTRAINT fk_source FOREIGN KEY (source_character_id) REFERENCES characters(id) ON DELETE CASCADE,
    CONSTRAINT fk_target FOREIGN KEY (target_character_id) REFERENCES characters(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS character_mentions (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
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
