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
-- Events (feature 006)
-- -----------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS events (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(255) NOT NULL,
    description TEXT,
    start_date  DATE,
    end_date    DATE,
    type        VARCHAR(50) NOT NULL,
    is_deleted  BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at  TIMESTAMP,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_event_name_not_blank CHECK (BTRIM(name) <> ''),
    CONSTRAINT ck_event_type CHECK (type IN ('War', 'Battle', 'Birth', 'Death', 'Beginning', 'Ending', 'Misc')),
    CONSTRAINT ck_event_dates CHECK (end_date IS NULL OR end_date >= start_date)
);

-- Each relationship is stored once, in its forward direction (e.g. "A CAUSES B");
-- the inverse ("B caused by A") is derived. RELATED_TO is stored with source_event_id < target_event_id.
CREATE TABLE IF NOT EXISTS event_relationships (
    id                 BIGSERIAL PRIMARY KEY,
    source_event_id    BIGINT NOT NULL,
    target_event_id    BIGINT NOT NULL,
    relationship_type  VARCHAR(20) NOT NULL,
    created_at         TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_event_rel_source FOREIGN KEY (source_event_id) REFERENCES events(id) ON DELETE CASCADE,
    CONSTRAINT fk_event_rel_target FOREIGN KEY (target_event_id) REFERENCES events(id) ON DELETE CASCADE,
    CONSTRAINT uk_event_relationship UNIQUE (source_event_id, target_event_id, relationship_type),
    CONSTRAINT ck_event_rel_not_self CHECK (source_event_id <> target_event_id),
    CONSTRAINT ck_event_rel_type CHECK (relationship_type IN ('BEFORE', 'SAME_TIME', 'CAUSES', 'PART_OF', 'RELATED_TO'))
);

CREATE TABLE IF NOT EXISTS event_series (
    event_id    BIGINT NOT NULL,
    series_id   BIGINT NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (event_id, series_id),
    CONSTRAINT fk_event_series_event FOREIGN KEY (event_id) REFERENCES events(id) ON DELETE CASCADE,
    CONSTRAINT fk_event_series_target FOREIGN KEY (series_id) REFERENCES series(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS event_books (
    event_id    BIGINT NOT NULL,
    book_id     BIGINT NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (event_id, book_id),
    CONSTRAINT fk_event_books_event FOREIGN KEY (event_id) REFERENCES events(id) ON DELETE CASCADE,
    CONSTRAINT fk_event_books_target FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS event_chapters (
    event_id    BIGINT NOT NULL,
    chapter_id  BIGINT NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (event_id, chapter_id),
    CONSTRAINT fk_event_chapters_event FOREIGN KEY (event_id) REFERENCES events(id) ON DELETE CASCADE,
    CONSTRAINT fk_event_chapters_target FOREIGN KEY (chapter_id) REFERENCES chapters(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS event_characters (
    event_id    BIGINT NOT NULL,
    character_id BIGINT NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (event_id, character_id),
    CONSTRAINT fk_event_characters_event FOREIGN KEY (event_id) REFERENCES events(id) ON DELETE CASCADE,
    CONSTRAINT fk_event_characters_target FOREIGN KEY (character_id) REFERENCES characters(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS event_locations (
    event_id    BIGINT NOT NULL,
    location_id BIGINT NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (event_id, location_id),
    CONSTRAINT fk_event_locations_event FOREIGN KEY (event_id) REFERENCES events(id) ON DELETE CASCADE,
    CONSTRAINT fk_event_locations_target FOREIGN KEY (location_id) REFERENCES locations(id) ON DELETE CASCADE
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

CREATE INDEX IF NOT EXISTS idx_events_deleted_start ON events(is_deleted, start_date, id);
CREATE INDEX IF NOT EXISTS idx_events_type ON events(type);
CREATE INDEX IF NOT EXISTS idx_event_rel_source ON event_relationships(source_event_id, relationship_type);
CREATE INDEX IF NOT EXISTS idx_event_rel_target ON event_relationships(target_event_id);
CREATE INDEX IF NOT EXISTS idx_event_series_target ON event_series(series_id);
CREATE INDEX IF NOT EXISTS idx_event_books_target ON event_books(book_id);
CREATE INDEX IF NOT EXISTS idx_event_chapters_target ON event_chapters(chapter_id);
CREATE INDEX IF NOT EXISTS idx_event_characters_target ON event_characters(character_id);
CREATE INDEX IF NOT EXISTS idx_event_locations_target ON event_locations(location_id);

-- Feature 007: chapter pages ------------------------------------------------
-- Columns added with IF NOT EXISTS so existing databases pick them up.

ALTER TABLE chapters ADD COLUMN IF NOT EXISTS purpose TEXT;

-- Roles: POV, MAJOR, MINOR, MENTIONED.
ALTER TABLE character_chapters ADD COLUMN IF NOT EXISTS role VARCHAR(20) DEFAULT 'MINOR' NOT NULL;
ALTER TABLE character_chapters ADD COLUMN IF NOT EXISTS notes TEXT;

-- Roles: OCCURS, REFERENCED, FLASHBACK, FORESHADOWED.
ALTER TABLE event_chapters ADD COLUMN IF NOT EXISTS role VARCHAR(20) DEFAULT 'OCCURS' NOT NULL;
ALTER TABLE event_chapters ADD COLUMN IF NOT EXISTS important BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE event_chapters ADD COLUMN IF NOT EXISTS notes TEXT;

-- Roles: MAIN_SETTING, SETTING, MENTIONED.
CREATE TABLE IF NOT EXISTS location_chapters (
    location_id BIGINT NOT NULL,
    chapter_id  BIGINT NOT NULL,
    role        VARCHAR(20) NOT NULL DEFAULT 'SETTING',
    important   BOOLEAN NOT NULL DEFAULT FALSE,
    notes       TEXT,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (location_id, chapter_id),
    CONSTRAINT fk_location_chapters_location FOREIGN KEY (location_id) REFERENCES locations(id) ON DELETE CASCADE,
    CONSTRAINT fk_location_chapters_chapter FOREIGN KEY (chapter_id) REFERENCES chapters(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_location_chapters_chapter ON location_chapters(chapter_id);

-- The working draft of a chapter's outline or text: one row per chapter and kind, saved as the user edits.
CREATE TABLE IF NOT EXISTS chapter_documents (
    id          BIGSERIAL PRIMARY KEY,
    chapter_id  BIGINT NOT NULL,
    kind        VARCHAR(10) NOT NULL,
    content     TEXT NOT NULL,
    word_count  INT NOT NULL DEFAULT 0,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_chapter_documents_chapter FOREIGN KEY (chapter_id) REFERENCES chapters(id) ON DELETE CASCADE,
    CONSTRAINT uk_chapter_documents UNIQUE (chapter_id, kind),
    CONSTRAINT ck_chapter_documents_kind CHECK (kind IN ('OUTLINE', 'TEXT'))
);

-- Snapshots taken only when the user asks to save a new version.
CREATE TABLE IF NOT EXISTS chapter_versions (
    id              BIGSERIAL PRIMARY KEY,
    chapter_id      BIGINT NOT NULL,
    kind            VARCHAR(10) NOT NULL,
    version_number  INT NOT NULL,
    label           VARCHAR(255),
    content         TEXT NOT NULL,
    word_count      INT NOT NULL DEFAULT 0,
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_chapter_versions_chapter FOREIGN KEY (chapter_id) REFERENCES chapters(id) ON DELETE CASCADE,
    CONSTRAINT uk_chapter_versions UNIQUE (chapter_id, kind, version_number),
    CONSTRAINT ck_chapter_versions_kind CHECK (kind IN ('OUTLINE', 'TEXT'))
);

-- Feature 007: book pages ---------------------------------------------------

ALTER TABLE books ADD COLUMN IF NOT EXISTS purpose TEXT;

-- Same roles as the chapter links.
ALTER TABLE character_books ADD COLUMN IF NOT EXISTS role VARCHAR(20) DEFAULT 'MINOR' NOT NULL;
ALTER TABLE character_books ADD COLUMN IF NOT EXISTS notes TEXT;
ALTER TABLE event_books ADD COLUMN IF NOT EXISTS role VARCHAR(20) DEFAULT 'OCCURS' NOT NULL;
ALTER TABLE event_books ADD COLUMN IF NOT EXISTS important BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE event_books ADD COLUMN IF NOT EXISTS notes TEXT;
ALTER TABLE location_books ADD COLUMN IF NOT EXISTS role VARCHAR(20) DEFAULT 'SETTING' NOT NULL;
ALTER TABLE location_books ADD COLUMN IF NOT EXISTS important BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE location_books ADD COLUMN IF NOT EXISTS notes TEXT;

-- A book's outline: working draft and explicitly saved versions, as for chapters.
CREATE TABLE IF NOT EXISTS book_documents (
    id          BIGSERIAL PRIMARY KEY,
    book_id     BIGINT NOT NULL,
    kind        VARCHAR(10) NOT NULL,
    content     TEXT NOT NULL,
    word_count  INT NOT NULL DEFAULT 0,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_book_documents_book FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE,
    CONSTRAINT uk_book_documents UNIQUE (book_id, kind),
    CONSTRAINT ck_book_documents_kind CHECK (kind IN ('OUTLINE'))
);

CREATE TABLE IF NOT EXISTS book_versions (
    id              BIGSERIAL PRIMARY KEY,
    book_id         BIGINT NOT NULL,
    kind            VARCHAR(10) NOT NULL,
    version_number  INT NOT NULL,
    label           VARCHAR(255),
    content         TEXT NOT NULL,
    word_count      INT NOT NULL DEFAULT 0,
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_book_versions_book FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE,
    CONSTRAINT uk_book_versions UNIQUE (book_id, kind, version_number),
    CONSTRAINT ck_book_versions_kind CHECK (kind IN ('OUTLINE'))
);


-- -----------------------------------------------------------------------
-- Feature 008: story dates
-- -----------------------------------------------------------------------

-- Dates are day numbers on the series' timeline. Day 0 is the start of the first chapter that
-- isn't a prelude; earlier days are negative. events.start_date/end_date are no longer used.
ALTER TABLE chapters ADD COLUMN IF NOT EXISTS is_prelude BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE chapters ADD COLUMN IF NOT EXISTS start_day INT;
ALTER TABLE chapters ADD COLUMN IF NOT EXISTS end_day INT;
ALTER TABLE events ADD COLUMN IF NOT EXISTS start_day INT;
ALTER TABLE events ADD COLUMN IF NOT EXISTS end_day INT;
-- Whose timeline an event's days are counted on: one of the series it's linked to.
ALTER TABLE events ADD COLUMN IF NOT EXISTS timeline_series_id BIGINT;

-- A custom calendar for reading a series' day numbers as dates. One per series for now; the
-- table allows more later, since dates are stored as days rather than in any one calendar.
CREATE TABLE IF NOT EXISTS calendars (
    id                BIGSERIAL PRIMARY KEY,
    series_id         BIGINT NOT NULL,
    name              VARCHAR(100) NOT NULL,
    year_suffix       VARCHAR(20),
    day_zero_year     INT NOT NULL,
    day_zero_month    INT NOT NULL,
    day_zero_day      INT NOT NULL,
    day_zero_weekday  INT NOT NULL,
    created_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_calendars_series FOREIGN KEY (series_id) REFERENCES series(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS calendar_months (
    calendar_id  BIGINT NOT NULL,
    position     INT NOT NULL,
    name         VARCHAR(50) NOT NULL,
    days         INT NOT NULL,
    PRIMARY KEY (calendar_id, position),
    CONSTRAINT fk_calendar_months_calendar FOREIGN KEY (calendar_id) REFERENCES calendars(id) ON DELETE CASCADE,
    CONSTRAINT ck_calendar_months_days CHECK (days > 0)
);

CREATE TABLE IF NOT EXISTS calendar_weekdays (
    calendar_id  BIGINT NOT NULL,
    position     INT NOT NULL,
    name         VARCHAR(50) NOT NULL,
    PRIMARY KEY (calendar_id, position),
    CONSTRAINT fk_calendar_weekdays_calendar FOREIGN KEY (calendar_id) REFERENCES calendars(id) ON DELETE CASCADE
);

-- -----------------------------------------------------------------------
-- Feature 009: objects
-- -----------------------------------------------------------------------

-- Things in the story: the One Ring, the sword Sting, a horse. Each belongs to one series.
-- Categories: WEAPON, ARMOR, JEWELRY, ARTIFACT, TOOL, DOCUMENT, CLOTHING, VEHICLE, ANIMAL, OTHER.
CREATE TABLE IF NOT EXISTS story_objects (
    id          BIGSERIAL PRIMARY KEY,
    series_id   BIGINT NOT NULL,
    name        VARCHAR(255) NOT NULL,
    category    VARCHAR(20) NOT NULL,
    description TEXT,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_story_objects_series FOREIGN KEY (series_id) REFERENCES series(id) ON DELETE CASCADE
);

-- Roles: OWNER, CARRIER, CREATOR, HANDLER, OTHER.
CREATE TABLE IF NOT EXISTS object_characters (
    object_id    BIGINT NOT NULL,
    character_id BIGINT NOT NULL,
    role         VARCHAR(20) NOT NULL DEFAULT 'OWNER',
    notes        TEXT,
    created_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (object_id, character_id),
    CONSTRAINT fk_object_characters_object FOREIGN KEY (object_id) REFERENCES story_objects(id) ON DELETE CASCADE,
    CONSTRAINT fk_object_characters_target FOREIGN KEY (character_id) REFERENCES characters(id) ON DELETE CASCADE
);

-- Roles: APPEARS, USED, MENTIONED.
CREATE TABLE IF NOT EXISTS object_books (
    object_id   BIGINT NOT NULL,
    book_id     BIGINT NOT NULL,
    role        VARCHAR(20) NOT NULL DEFAULT 'APPEARS',
    important   BOOLEAN NOT NULL DEFAULT FALSE,
    notes       TEXT,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (object_id, book_id),
    CONSTRAINT fk_object_books_object FOREIGN KEY (object_id) REFERENCES story_objects(id) ON DELETE CASCADE,
    CONSTRAINT fk_object_books_target FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS object_chapters (
    object_id   BIGINT NOT NULL,
    chapter_id  BIGINT NOT NULL,
    role        VARCHAR(20) NOT NULL DEFAULT 'APPEARS',
    important   BOOLEAN NOT NULL DEFAULT FALSE,
    notes       TEXT,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (object_id, chapter_id),
    CONSTRAINT fk_object_chapters_object FOREIGN KEY (object_id) REFERENCES story_objects(id) ON DELETE CASCADE,
    CONSTRAINT fk_object_chapters_target FOREIGN KEY (chapter_id) REFERENCES chapters(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_story_objects_series ON story_objects(series_id);
CREATE INDEX IF NOT EXISTS idx_object_characters_target ON object_characters(character_id);
CREATE INDEX IF NOT EXISTS idx_object_books_target ON object_books(book_id);
CREATE INDEX IF NOT EXISTS idx_object_chapters_target ON object_chapters(chapter_id);
