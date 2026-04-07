-- Seed data for development

INSERT INTO series (title, description)
SELECT 'The Lord of the Rings', 'An epic fantasy trilogy set in Middle-earth.'
WHERE NOT EXISTS (
        SELECT 1 FROM series s WHERE s.title = 'The Lord of the Rings'
);

INSERT INTO books (series_id, title, description, order_number)
SELECT s.id, 'The Fellowship of the Ring', 'Book 1B: The journey begins.', 1
FROM series s
WHERE s.title = 'The Lord of the Rings'
    AND NOT EXISTS (
            SELECT 1
            FROM books b
            WHERE b.series_id = s.id
                AND b.order_number = 1
    );

INSERT INTO books (series_id, title, description, order_number)
SELECT s.id, 'The Two Towers', 'Book 2: The war escalates.', 2
FROM series s
WHERE s.title = 'The Lord of the Rings'
    AND NOT EXISTS (
            SELECT 1
            FROM books b
            WHERE b.series_id = s.id
                AND b.order_number = 2
    );

INSERT INTO books (series_id, title, description, order_number)
SELECT s.id, 'The Return of the King', 'Book 3: The final battle.', 3
FROM series s
WHERE s.title = 'The Lord of the Rings'
    AND NOT EXISTS (
            SELECT 1
            FROM books b
            WHERE b.series_id = s.id
                AND b.order_number = 3
    );

INSERT INTO chapters (book_id, title, description, order_number)
SELECT b.id, 'A Long-expected Party', 'Bilbo''s birthday celebration.', 1
FROM books b
JOIN series s ON s.id = b.series_id
WHERE s.title = 'The Lord of the Rings'
    AND b.order_number = 1
    AND NOT EXISTS (
            SELECT 1
            FROM chapters c
            WHERE c.book_id = b.id
                AND c.order_number = 1
    );

INSERT INTO chapters (book_id, title, description, order_number)
SELECT b.id, 'The Shadow of the Past', 'Gandalf reveals the truth.', 2
FROM books b
JOIN series s ON s.id = b.series_id
WHERE s.title = 'The Lord of the Rings'
    AND b.order_number = 1
    AND NOT EXISTS (
            SELECT 1
            FROM chapters c
            WHERE c.book_id = b.id
                AND c.order_number = 2
    );

INSERT INTO chapters (book_id, title, description, order_number)
SELECT b.id, 'The Departure of Boromir', 'A tragic loss.', 1
FROM books b
JOIN series s ON s.id = b.series_id
WHERE s.title = 'The Lord of the Rings'
    AND b.order_number = 2
    AND NOT EXISTS (
            SELECT 1
            FROM chapters c
            WHERE c.book_id = b.id
                AND c.order_number = 1
    );

INSERT INTO chapters (book_id, title, description, order_number)
SELECT b.id, 'The Return of the King', 'Aragorn is crowned.', 1
FROM books b
JOIN series s ON s.id = b.series_id
WHERE s.title = 'The Lord of the Rings'
    AND b.order_number = 3
    AND NOT EXISTS (
            SELECT 1
            FROM chapters c
            WHERE c.book_id = b.id
                AND c.order_number = 1
    );

INSERT INTO characters (series_id, first_name, middle_name, last_name, title, age, biography, height, weight, gender, eye_color, hair_color)
SELECT s.id, 'Aragorn', NULL, 'Elessar', 'King', 87, 'Heir to the throne of Gondor, raised by elves in Rivendell.', '6''2"', '195 lbs', 'Male', 'Grey', 'Dark Brown'
FROM series s
WHERE s.title = 'The Lord of the Rings'
    AND NOT EXISTS (
            SELECT 1
            FROM characters c
            WHERE c.series_id = s.id
                AND c.first_name = 'Aragorn'
                AND c.last_name = 'Elessar'
    );

INSERT INTO characters (series_id, first_name, middle_name, last_name, title, age, biography, height, weight, gender, eye_color, hair_color)
SELECT s.id, 'Arwen', NULL, 'Undómiel', 'Lady', 2778, 'Half-elven daughter of Elrond, forsook her immortality for love.', '5''8"', '130 lbs', 'Female', 'Grey', 'Dark'
FROM series s
WHERE s.title = 'The Lord of the Rings'
    AND NOT EXISTS (
            SELECT 1
            FROM characters c
            WHERE c.series_id = s.id
                AND c.first_name = 'Arwen'
                AND c.last_name = 'Undómiel'
    );

INSERT INTO characters (series_id, first_name, middle_name, last_name, title, age, biography, height, weight, gender, eye_color, hair_color)
SELECT s.id, 'Elrond', NULL, NULL, 'Lord', 6000, 'Master of Rivendell, keeper of the ring Vilya.', '6''0"', '175 lbs', 'Male', 'Silver', 'Dark'
FROM series s
WHERE s.title = 'The Lord of the Rings'
    AND NOT EXISTS (
            SELECT 1
            FROM characters c
            WHERE c.series_id = s.id
                AND c.first_name = 'Elrond'
                AND c.last_name IS NULL
    );

INSERT INTO character_books (character_id, book_id)
SELECT c.id, b.id
FROM characters c
JOIN series s ON s.id = c.series_id
JOIN books b ON b.series_id = s.id
WHERE s.title = 'The Lord of the Rings'
    AND c.first_name = 'Aragorn'
    AND c.last_name = 'Elessar'
    AND b.order_number = 1
    AND NOT EXISTS (
            SELECT 1
            FROM character_books cb
            WHERE cb.character_id = c.id
                AND cb.book_id = b.id
    );

INSERT INTO character_books (character_id, book_id)
SELECT c.id, b.id
FROM characters c
JOIN series s ON s.id = c.series_id
JOIN books b ON b.series_id = s.id
WHERE s.title = 'The Lord of the Rings'
    AND c.first_name = 'Aragorn'
    AND c.last_name = 'Elessar'
    AND b.order_number = 2
    AND NOT EXISTS (
            SELECT 1
            FROM character_books cb
            WHERE cb.character_id = c.id
                AND cb.book_id = b.id
    );

INSERT INTO character_books (character_id, book_id)
SELECT c.id, b.id
FROM characters c
JOIN series s ON s.id = c.series_id
JOIN books b ON b.series_id = s.id
WHERE s.title = 'The Lord of the Rings'
    AND c.first_name = 'Aragorn'
    AND c.last_name = 'Elessar'
    AND b.order_number = 3
    AND NOT EXISTS (
            SELECT 1
            FROM character_books cb
            WHERE cb.character_id = c.id
                AND cb.book_id = b.id
    );

INSERT INTO character_books (character_id, book_id)
SELECT c.id, b.id
FROM characters c
JOIN series s ON s.id = c.series_id
JOIN books b ON b.series_id = s.id
WHERE s.title = 'The Lord of the Rings'
    AND c.first_name = 'Arwen'
    AND c.last_name = 'Undómiel'
    AND b.order_number = 1
    AND NOT EXISTS (
            SELECT 1
            FROM character_books cb
            WHERE cb.character_id = c.id
                AND cb.book_id = b.id
    );

INSERT INTO character_books (character_id, book_id)
SELECT c.id, b.id
FROM characters c
JOIN series s ON s.id = c.series_id
JOIN books b ON b.series_id = s.id
WHERE s.title = 'The Lord of the Rings'
    AND c.first_name = 'Arwen'
    AND c.last_name = 'Undómiel'
    AND b.order_number = 2
    AND NOT EXISTS (
            SELECT 1
            FROM character_books cb
            WHERE cb.character_id = c.id
                AND cb.book_id = b.id
    );

INSERT INTO character_books (character_id, book_id)
SELECT c.id, b.id
FROM characters c
JOIN series s ON s.id = c.series_id
JOIN books b ON b.series_id = s.id
WHERE s.title = 'The Lord of the Rings'
    AND c.first_name = 'Elrond'
    AND c.last_name IS NULL
    AND b.order_number = 1
    AND NOT EXISTS (
            SELECT 1
            FROM character_books cb
            WHERE cb.character_id = c.id
                AND cb.book_id = b.id
    );

INSERT INTO character_chapters (character_id, chapter_id)
SELECT c.id, ch.id
FROM characters c
JOIN series s ON s.id = c.series_id
JOIN books b ON b.series_id = s.id
JOIN chapters ch ON ch.book_id = b.id
WHERE s.title = 'The Lord of the Rings'
    AND c.first_name = 'Aragorn'
    AND c.last_name = 'Elessar'
    AND b.order_number = 1
    AND ch.order_number = 1
    AND NOT EXISTS (
            SELECT 1
            FROM character_chapters cc
            WHERE cc.character_id = c.id
                AND cc.chapter_id = ch.id
    );

INSERT INTO character_chapters (character_id, chapter_id)
SELECT c.id, ch.id
FROM characters c
JOIN series s ON s.id = c.series_id
JOIN books b ON b.series_id = s.id
JOIN chapters ch ON ch.book_id = b.id
WHERE s.title = 'The Lord of the Rings'
    AND c.first_name = 'Aragorn'
    AND c.last_name = 'Elessar'
    AND b.order_number = 1
    AND ch.order_number = 2
    AND NOT EXISTS (
            SELECT 1
            FROM character_chapters cc
            WHERE cc.character_id = c.id
                AND cc.chapter_id = ch.id
    );

INSERT INTO character_chapters (character_id, chapter_id)
SELECT c.id, ch.id
FROM characters c
JOIN series s ON s.id = c.series_id
JOIN books b ON b.series_id = s.id
JOIN chapters ch ON ch.book_id = b.id
WHERE s.title = 'The Lord of the Rings'
    AND c.first_name = 'Aragorn'
    AND c.last_name = 'Elessar'
    AND b.order_number = 2
    AND ch.order_number = 1
    AND NOT EXISTS (
            SELECT 1
            FROM character_chapters cc
            WHERE cc.character_id = c.id
                AND cc.chapter_id = ch.id
    );

INSERT INTO character_chapters (character_id, chapter_id)
SELECT c.id, ch.id
FROM characters c
JOIN series s ON s.id = c.series_id
JOIN books b ON b.series_id = s.id
JOIN chapters ch ON ch.book_id = b.id
WHERE s.title = 'The Lord of the Rings'
    AND c.first_name = 'Aragorn'
    AND c.last_name = 'Elessar'
    AND b.order_number = 3
    AND ch.order_number = 1
    AND NOT EXISTS (
            SELECT 1
            FROM character_chapters cc
            WHERE cc.character_id = c.id
                AND cc.chapter_id = ch.id
    );

INSERT INTO character_chapters (character_id, chapter_id)
SELECT c.id, ch.id
FROM characters c
JOIN series s ON s.id = c.series_id
JOIN books b ON b.series_id = s.id
JOIN chapters ch ON ch.book_id = b.id
WHERE s.title = 'The Lord of the Rings'
    AND c.first_name = 'Arwen'
    AND c.last_name = 'Undómiel'
    AND b.order_number = 1
    AND ch.order_number = 1
    AND NOT EXISTS (
            SELECT 1
            FROM character_chapters cc
            WHERE cc.character_id = c.id
                AND cc.chapter_id = ch.id
    );

INSERT INTO character_chapters (character_id, chapter_id)
SELECT c.id, ch.id
FROM characters c
JOIN series s ON s.id = c.series_id
JOIN books b ON b.series_id = s.id
JOIN chapters ch ON ch.book_id = b.id
WHERE s.title = 'The Lord of the Rings'
    AND c.first_name = 'Elrond'
    AND c.last_name IS NULL
    AND b.order_number = 1
    AND ch.order_number = 1
    AND NOT EXISTS (
            SELECT 1
            FROM character_chapters cc
            WHERE cc.character_id = c.id
                AND cc.chapter_id = ch.id
    );

INSERT INTO character_chapters (character_id, chapter_id)
SELECT c.id, ch.id
FROM characters c
JOIN series s ON s.id = c.series_id
JOIN books b ON b.series_id = s.id
JOIN chapters ch ON ch.book_id = b.id
WHERE s.title = 'The Lord of the Rings'
    AND c.first_name = 'Elrond'
    AND c.last_name IS NULL
    AND b.order_number = 1
    AND ch.order_number = 2
    AND NOT EXISTS (
            SELECT 1
            FROM character_chapters cc
            WHERE cc.character_id = c.id
                AND cc.chapter_id = ch.id
    );

INSERT INTO character_relationships (source_character_id, target_character_id, relationship_type)
SELECT src.id, tgt.id, 'married to'
FROM characters src
JOIN characters tgt ON src.series_id = tgt.series_id
JOIN series s ON s.id = src.series_id
WHERE s.title = 'The Lord of the Rings'
    AND src.first_name = 'Aragorn'
    AND src.last_name = 'Elessar'
    AND tgt.first_name = 'Arwen'
    AND tgt.last_name = 'Undómiel'
    AND NOT EXISTS (
            SELECT 1
            FROM character_relationships r
            WHERE r.source_character_id = src.id
                AND r.target_character_id = tgt.id
                AND r.relationship_type = 'married to'
    );

INSERT INTO character_relationships (source_character_id, target_character_id, relationship_type)
SELECT src.id, tgt.id, 'married to'
FROM characters src
JOIN characters tgt ON src.series_id = tgt.series_id
JOIN series s ON s.id = src.series_id
WHERE s.title = 'The Lord of the Rings'
    AND src.first_name = 'Arwen'
    AND src.last_name = 'Undómiel'
    AND tgt.first_name = 'Aragorn'
    AND tgt.last_name = 'Elessar'
    AND NOT EXISTS (
            SELECT 1
            FROM character_relationships r
            WHERE r.source_character_id = src.id
                AND r.target_character_id = tgt.id
                AND r.relationship_type = 'married to'
    );

INSERT INTO character_relationships (source_character_id, target_character_id, relationship_type)
SELECT src.id, tgt.id, 'daughter of'
FROM characters src
JOIN characters tgt ON src.series_id = tgt.series_id
JOIN series s ON s.id = src.series_id
WHERE s.title = 'The Lord of the Rings'
    AND src.first_name = 'Arwen'
    AND src.last_name = 'Undómiel'
    AND tgt.first_name = 'Elrond'
    AND tgt.last_name IS NULL
    AND NOT EXISTS (
            SELECT 1
            FROM character_relationships r
            WHERE r.source_character_id = src.id
                AND r.target_character_id = tgt.id
                AND r.relationship_type = 'daughter of'
    );

INSERT INTO character_relationships (source_character_id, target_character_id, relationship_type)
SELECT src.id, tgt.id, 'father of'
FROM characters src
JOIN characters tgt ON src.series_id = tgt.series_id
JOIN series s ON s.id = src.series_id
WHERE s.title = 'The Lord of the Rings'
    AND src.first_name = 'Elrond'
    AND src.last_name IS NULL
    AND tgt.first_name = 'Arwen'
    AND tgt.last_name = 'Undómiel'
    AND NOT EXISTS (
            SELECT 1
            FROM character_relationships r
            WHERE r.source_character_id = src.id
                AND r.target_character_id = tgt.id
                AND r.relationship_type = 'father of'
    );
