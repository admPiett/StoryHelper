-- Sample data: The Lord of the Rings, with three books, four chapters and three characters.
--
-- A repeatable migration: Flyway runs it after the versioned migrations, and again whenever this
-- file changes, so every statement only inserts what's missing. It's loaded by the default H2 setup
-- and by the tests (some of which use series 1, its first book and chapter, and character 1), not
-- by the postgres profile.

INSERT INTO series (title, description)
SELECT 'The Lord of the Rings', 'An epic fantasy trilogy set in Middle-earth.'
WHERE NOT EXISTS (SELECT 1 FROM series s WHERE s.title = 'The Lord of the Rings');

-- The world the story takes place in, written once: a setting already there is left alone.
UPDATE series
SET setting = 'Middle-earth at the end of the Third Age. Three thousand years after the Last Alliance of Elves and Men overthrew Sauron, the Dark Lord has risen again in Mordor and seeks the One Ring, which he forged to rule the other Rings of Power. The Elves are leaving for the West; the Dúnedain of the North have dwindled to wandering Rangers, and Gondor holds the line against Mordor without a king.'
WHERE title = 'The Lord of the Rings' AND setting IS NULL;

-- Books ---------------------------------------------------------------------------

INSERT INTO books (series_id, title, description, order_number)
SELECT s.id, 'The Fellowship of the Ring', 'Book 1: The journey begins.', 1
FROM series s
WHERE s.title = 'The Lord of the Rings'
    AND NOT EXISTS (SELECT 1 FROM books b WHERE b.series_id = s.id AND b.order_number = 1);

INSERT INTO books (series_id, title, description, order_number)
SELECT s.id, 'The Two Towers', 'Book 2: The war escalates.', 2
FROM series s
WHERE s.title = 'The Lord of the Rings'
    AND NOT EXISTS (SELECT 1 FROM books b WHERE b.series_id = s.id AND b.order_number = 2);

INSERT INTO books (series_id, title, description, order_number)
SELECT s.id, 'The Return of the King', 'Book 3: The final battle.', 3
FROM series s
WHERE s.title = 'The Lord of the Rings'
    AND NOT EXISTS (SELECT 1 FROM books b WHERE b.series_id = s.id AND b.order_number = 3);

-- Chapters ------------------------------------------------------------------------

INSERT INTO chapters (book_id, title, description, order_number)
SELECT b.id, 'A Long-expected Party', 'Bilbo''s birthday celebration.', 1
FROM books b JOIN series s ON s.id = b.series_id
WHERE s.title = 'The Lord of the Rings' AND b.order_number = 1
    AND NOT EXISTS (SELECT 1 FROM chapters c WHERE c.book_id = b.id AND c.order_number = 1);

INSERT INTO chapters (book_id, title, description, order_number)
SELECT b.id, 'The Shadow of the Past', 'Gandalf reveals the truth.', 2
FROM books b JOIN series s ON s.id = b.series_id
WHERE s.title = 'The Lord of the Rings' AND b.order_number = 1
    AND NOT EXISTS (SELECT 1 FROM chapters c WHERE c.book_id = b.id AND c.order_number = 2);

INSERT INTO chapters (book_id, title, description, order_number)
SELECT b.id, 'The Departure of Boromir', 'A tragic loss.', 1
FROM books b JOIN series s ON s.id = b.series_id
WHERE s.title = 'The Lord of the Rings' AND b.order_number = 2
    AND NOT EXISTS (SELECT 1 FROM chapters c WHERE c.book_id = b.id AND c.order_number = 1);

INSERT INTO chapters (book_id, title, description, order_number)
SELECT b.id, 'The Return of the King', 'Aragorn is crowned.', 1
FROM books b JOIN series s ON s.id = b.series_id
WHERE s.title = 'The Lord of the Rings' AND b.order_number = 3
    AND NOT EXISTS (SELECT 1 FROM chapters c WHERE c.book_id = b.id AND c.order_number = 1);

-- Characters ----------------------------------------------------------------------
-- Each is an element (its full name and biography), its character details, then its series.
-- A character element with no series yet is one this script has just added.

INSERT INTO story_elements (kind, name, description)
SELECT 'CHARACTER', 'King Aragorn Elessar', 'Heir to the throne of Gondor, raised by elves in Rivendell.'
WHERE NOT EXISTS (
    SELECT 1 FROM story_elements e
    JOIN element_series es ON es.element_id = e.id
    JOIN series s ON s.id = es.series_id
    WHERE s.title = 'The Lord of the Rings' AND e.kind = 'CHARACTER' AND e.name = 'King Aragorn Elessar');

INSERT INTO characters (element_id, first_name, last_name, title, age, height, weight, gender, eye_color, hair_color)
SELECT e.id, 'Aragorn', 'Elessar', 'King', 87, '6''2"', '195 lbs', 'Male', 'Grey', 'Dark Brown'
FROM story_elements e
WHERE e.kind = 'CHARACTER' AND e.name = 'King Aragorn Elessar'
    AND NOT EXISTS (SELECT 1 FROM characters c WHERE c.element_id = e.id);

INSERT INTO element_series (element_id, series_id)
SELECT e.id, s.id
FROM story_elements e, series s
WHERE e.kind = 'CHARACTER' AND e.name = 'King Aragorn Elessar' AND s.title = 'The Lord of the Rings'
    AND NOT EXISTS (SELECT 1 FROM element_series es WHERE es.element_id = e.id);

INSERT INTO story_elements (kind, name, description)
SELECT 'CHARACTER', 'Lady Arwen Undómiel', 'Half-elven daughter of Elrond, forsook her immortality for love.'
WHERE NOT EXISTS (
    SELECT 1 FROM story_elements e
    JOIN element_series es ON es.element_id = e.id
    JOIN series s ON s.id = es.series_id
    WHERE s.title = 'The Lord of the Rings' AND e.kind = 'CHARACTER' AND e.name = 'Lady Arwen Undómiel');

INSERT INTO characters (element_id, first_name, last_name, title, age, height, weight, gender, eye_color, hair_color)
SELECT e.id, 'Arwen', 'Undómiel', 'Lady', 2778, '5''8"', '130 lbs', 'Female', 'Grey', 'Dark'
FROM story_elements e
WHERE e.kind = 'CHARACTER' AND e.name = 'Lady Arwen Undómiel'
    AND NOT EXISTS (SELECT 1 FROM characters c WHERE c.element_id = e.id);

INSERT INTO element_series (element_id, series_id)
SELECT e.id, s.id
FROM story_elements e, series s
WHERE e.kind = 'CHARACTER' AND e.name = 'Lady Arwen Undómiel' AND s.title = 'The Lord of the Rings'
    AND NOT EXISTS (SELECT 1 FROM element_series es WHERE es.element_id = e.id);

INSERT INTO story_elements (kind, name, description)
SELECT 'CHARACTER', 'Lord Elrond', 'Master of Rivendell, keeper of the ring Vilya.'
WHERE NOT EXISTS (
    SELECT 1 FROM story_elements e
    JOIN element_series es ON es.element_id = e.id
    JOIN series s ON s.id = es.series_id
    WHERE s.title = 'The Lord of the Rings' AND e.kind = 'CHARACTER' AND e.name = 'Lord Elrond');

INSERT INTO characters (element_id, first_name, title, age, height, weight, gender, eye_color, hair_color)
SELECT e.id, 'Elrond', 'Lord', 6000, '6''0"', '175 lbs', 'Male', 'Silver', 'Dark'
FROM story_elements e
WHERE e.kind = 'CHARACTER' AND e.name = 'Lord Elrond'
    AND NOT EXISTS (SELECT 1 FROM characters c WHERE c.element_id = e.id);

INSERT INTO element_series (element_id, series_id)
SELECT e.id, s.id
FROM story_elements e, series s
WHERE e.kind = 'CHARACTER' AND e.name = 'Lord Elrond' AND s.title = 'The Lord of the Rings'
    AND NOT EXISTS (SELECT 1 FROM element_series es WHERE es.element_id = e.id);

-- Books and chapters the characters are in, as minor characters -------------------

INSERT INTO element_books (element_id, book_id, role)
SELECT e.id, b.id, 'MINOR'
FROM story_elements e
JOIN element_series es ON es.element_id = e.id
JOIN series s ON s.id = es.series_id
JOIN books b ON b.series_id = s.id
WHERE s.title = 'The Lord of the Rings' AND e.kind = 'CHARACTER'
    AND ((e.name = 'King Aragorn Elessar' AND b.order_number IN (1, 2, 3))
        OR (e.name = 'Lady Arwen Undómiel' AND b.order_number IN (1, 2))
        OR (e.name = 'Lord Elrond' AND b.order_number = 1))
    AND NOT EXISTS (SELECT 1 FROM element_books eb WHERE eb.element_id = e.id AND eb.book_id = b.id);

INSERT INTO element_chapters (element_id, chapter_id, role)
SELECT e.id, c.id, 'MINOR'
FROM story_elements e
JOIN element_series es ON es.element_id = e.id
JOIN series s ON s.id = es.series_id
JOIN books b ON b.series_id = s.id
JOIN chapters c ON c.book_id = b.id
WHERE s.title = 'The Lord of the Rings' AND e.kind = 'CHARACTER'
    AND ((e.name = 'King Aragorn Elessar' AND ((b.order_number = 1 AND c.order_number IN (1, 2)) OR (b.order_number IN (2, 3) AND c.order_number = 1)))
        OR (e.name = 'Lady Arwen Undómiel' AND b.order_number = 1 AND c.order_number = 1)
        OR (e.name = 'Lord Elrond' AND b.order_number = 1 AND c.order_number IN (1, 2)))
    AND NOT EXISTS (SELECT 1 FROM element_chapters ec WHERE ec.element_id = e.id AND ec.chapter_id = c.id);

-- Relationships -------------------------------------------------------------------

INSERT INTO character_relationships (source_character_id, target_character_id, relationship_type)
SELECT src.id, tgt.id, pair.relationship_type
FROM (
    SELECT 'King Aragorn Elessar' AS source_name, 'Lady Arwen Undómiel' AS target_name, 'married to' AS relationship_type
    UNION ALL SELECT 'Lady Arwen Undómiel', 'King Aragorn Elessar', 'married to'
    UNION ALL SELECT 'Lady Arwen Undómiel', 'Lord Elrond', 'daughter of'
    UNION ALL SELECT 'Lord Elrond', 'Lady Arwen Undómiel', 'father of'
) pair
JOIN story_elements src ON src.kind = 'CHARACTER' AND src.name = pair.source_name
JOIN element_series src_series ON src_series.element_id = src.id
JOIN story_elements tgt ON tgt.kind = 'CHARACTER' AND tgt.name = pair.target_name
JOIN element_series tgt_series ON tgt_series.element_id = tgt.id AND tgt_series.series_id = src_series.series_id
JOIN series s ON s.id = src_series.series_id
WHERE s.title = 'The Lord of the Rings'
    AND NOT EXISTS (
        SELECT 1 FROM character_relationships r
        WHERE r.source_character_id = src.id AND r.target_character_id = tgt.id
            AND r.relationship_type = pair.relationship_type);

-- Organizations -------------------------------------------------------------------
-- Each is an element (its name, type and description), its organization row, then its series.
-- An organization of one of these names with no series yet is one this script has just added.

INSERT INTO story_elements (kind, name, type, description)
SELECT 'ORGANIZATION', o.name, o.type, o.description
FROM (
    SELECT 'The Fellowship of the Ring' AS name, 'OTHER' AS type, 'Nine walkers sent from Rivendell to destroy the One Ring.' AS description
    UNION ALL SELECT 'Rangers of the North', 'ARMY', 'Wandering guardians of Eriador, led by Aragorn.'
    UNION ALL SELECT 'Dúnedain of the North', 'TRIBE', 'The last of the Men of Westernesse in the North.'
    UNION ALL SELECT 'The White Council', 'COUNCIL', 'The Wise of Middle-earth, gathered against the Shadow.'
    UNION ALL SELECT 'Army of Gondor', 'ARMY', 'The host of the South Kingdom, holding the line against Mordor.'
) o
WHERE NOT EXISTS (
    SELECT 1 FROM story_elements e
    JOIN element_series es ON es.element_id = e.id
    JOIN series s ON s.id = es.series_id
    WHERE s.title = 'The Lord of the Rings' AND e.kind = 'ORGANIZATION' AND e.name = o.name);

INSERT INTO organizations (element_id)
SELECT e.id
FROM story_elements e
WHERE e.kind = 'ORGANIZATION'
    AND e.name IN ('The Fellowship of the Ring', 'Rangers of the North', 'Dúnedain of the North', 'The White Council', 'Army of Gondor')
    AND NOT EXISTS (SELECT 1 FROM organizations o WHERE o.element_id = e.id);

INSERT INTO element_series (element_id, series_id)
SELECT e.id, s.id
FROM story_elements e, series s
WHERE e.kind = 'ORGANIZATION'
    AND e.name IN ('The Fellowship of the Ring', 'Rangers of the North', 'Dúnedain of the North', 'The White Council', 'Army of Gondor')
    AND s.title = 'The Lord of the Rings'
    AND NOT EXISTS (SELECT 1 FROM element_series es WHERE es.element_id = e.id);

-- Organization links --------------------------------------------------------------
-- Stored from the pair's source: a character's link to an organization from the character, and
-- "part of" from the part. Aragorn's membership of the Fellowship has a period: from the end of
-- "The Shadow of the Past" until the start of "The Departure of Boromir".

INSERT INTO element_links (source_id, target_id, role)
SELECT src.id, tgt.id, pair.role
FROM (
    SELECT 'CHARACTER' AS source_kind, 'King Aragorn Elessar' AS source_name, 'Rangers of the North' AS target_name, 'LEADER' AS role
    UNION ALL SELECT 'CHARACTER', 'King Aragorn Elessar', 'The Fellowship of the Ring', 'MEMBER'
    UNION ALL SELECT 'CHARACTER', 'Lord Elrond', 'The Fellowship of the Ring', 'FOUNDER'
    UNION ALL SELECT 'CHARACTER', 'Lord Elrond', 'The White Council', 'MEMBER'
    UNION ALL SELECT 'ORGANIZATION', 'Rangers of the North', 'Dúnedain of the North', 'PART_OF'
    UNION ALL SELECT 'ORGANIZATION', 'Rangers of the North', 'Army of Gondor', 'ALLY'
) pair
JOIN story_elements src ON src.kind = pair.source_kind AND src.name = pair.source_name
JOIN element_series src_series ON src_series.element_id = src.id
JOIN story_elements tgt ON tgt.kind = 'ORGANIZATION' AND tgt.name = pair.target_name
JOIN element_series tgt_series ON tgt_series.element_id = tgt.id AND tgt_series.series_id = src_series.series_id
JOIN series s ON s.id = src_series.series_id
WHERE s.title = 'The Lord of the Rings'
    AND NOT EXISTS (
        SELECT 1 FROM element_links l
        WHERE l.source_id = src.id AND l.target_id = tgt.id AND l.role = pair.role);

INSERT INTO relationship_periods (element_link_id, timeline_series_id, start_type, start_chapter_id, start_edge,
                                  end_type, end_chapter_id, end_edge)
SELECT l.id, s.id, 'CHAPTER', start_chapter.id, 'END', 'CHAPTER', end_chapter.id, 'START'
FROM element_links l
JOIN story_elements src ON src.id = l.source_id AND src.kind = 'CHARACTER' AND src.name = 'King Aragorn Elessar'
JOIN story_elements tgt ON tgt.id = l.target_id AND tgt.kind = 'ORGANIZATION' AND tgt.name = 'The Fellowship of the Ring'
JOIN element_series es ON es.element_id = tgt.id
JOIN series s ON s.id = es.series_id AND s.title = 'The Lord of the Rings'
JOIN books start_book ON start_book.series_id = s.id AND start_book.order_number = 1
JOIN chapters start_chapter ON start_chapter.book_id = start_book.id AND start_chapter.order_number = 2
JOIN books end_book ON end_book.series_id = s.id AND end_book.order_number = 2
JOIN chapters end_chapter ON end_chapter.book_id = end_book.id AND end_chapter.order_number = 1
WHERE l.role = 'MEMBER'
    AND NOT EXISTS (SELECT 1 FROM relationship_periods p WHERE p.element_link_id = l.id);
