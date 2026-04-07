-- PostgreSQL seed data for Story Helper
-- Optional: run after schema.sql to populate development/demo data.
-- Safe to re-run — uses ON CONFLICT DO NOTHING.

-- -----------------------------------------------------------------------
-- Series
-- -----------------------------------------------------------------------

INSERT INTO series (id, title, description, is_deleted, created_at, updated_at)
VALUES
    (1, 'The Lord of the Rings', 'An epic fantasy trilogy set in Middle-earth.', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

SELECT setval('series_id_seq', (SELECT MAX(id) FROM series));

-- -----------------------------------------------------------------------
-- Books
-- -----------------------------------------------------------------------

INSERT INTO books (id, series_id, title, description, order_number, created_at, updated_at)
VALUES
    (1, 1, 'The Fellowship of the Ring', 'Book 1A: The journey begins.', 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (2, 1, 'The Two Towers', 'Book 2: The war escalates.', 2, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (3, 1, 'The Return of the King', 'Book 3: The final battle.', 3, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

SELECT setval('books_id_seq', (SELECT MAX(id) FROM books));

-- -----------------------------------------------------------------------
-- Chapters
-- -----------------------------------------------------------------------

INSERT INTO chapters (id, book_id, title, description, order_number, created_at, updated_at)
VALUES
    (1, 1, 'A Long-expected Party', 'Bilbo''s birthday celebration.', 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (2, 1, 'The Shadow of the Past', 'Gandalf reveals the truth.', 2, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (3, 2, 'The Departure of Boromir', 'A tragic loss.', 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (4, 3, 'The Return of the King', 'Aragorn is crowned.', 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

SELECT setval('chapters_id_seq', (SELECT MAX(id) FROM chapters));

-- -----------------------------------------------------------------------
-- Characters
-- -----------------------------------------------------------------------

INSERT INTO characters (id, series_id, first_name, middle_name, last_name, title, age, biography, height, weight, gender, eye_color, hair_color)
VALUES
    (1, 1, 'Aragorn', NULL,  'Elessar',   'King',  87,   'Heir to the throne of Gondor, raised by elves in Rivendell.',            '6''2"', '195 lbs', 'Male',   'Grey',   'Dark Brown'),
    (2, 1, 'Arwen',   NULL,  'Undómiel',  'Lady',  2778, 'Half-elven daughter of Elrond, forsook her immortality for love.',       '5''8"', '130 lbs', 'Female', 'Grey',   'Dark'),
    (3, 1, 'Elrond',  NULL,  NULL,        'Lord',  6000, 'Master of Rivendell, keeper of the ring Vilya.',                         '6''0"', '175 lbs', 'Male',   'Silver', 'Dark')
ON CONFLICT (id) DO NOTHING;

SELECT setval('characters_id_seq', (SELECT MAX(id) FROM characters));

-- -----------------------------------------------------------------------
-- Character-Book Associations
-- -----------------------------------------------------------------------

INSERT INTO character_books (character_id, book_id, created_at)
VALUES
    (1, 1, CURRENT_TIMESTAMP),
    (1, 2, CURRENT_TIMESTAMP),
    (1, 3, CURRENT_TIMESTAMP),
    (2, 1, CURRENT_TIMESTAMP),
    (2, 2, CURRENT_TIMESTAMP),
    (3, 1, CURRENT_TIMESTAMP)
ON CONFLICT (character_id, book_id) DO NOTHING;

-- -----------------------------------------------------------------------
-- Character-Chapter Associations
-- -----------------------------------------------------------------------

INSERT INTO character_chapters (character_id, chapter_id, created_at)
VALUES
    (1, 1, CURRENT_TIMESTAMP),
    (1, 2, CURRENT_TIMESTAMP),
    (1, 3, CURRENT_TIMESTAMP),
    (1, 4, CURRENT_TIMESTAMP),
    (2, 1, CURRENT_TIMESTAMP),
    (3, 1, CURRENT_TIMESTAMP),
    (3, 2, CURRENT_TIMESTAMP)
ON CONFLICT (character_id, chapter_id) DO NOTHING;

-- -----------------------------------------------------------------------
-- Relationships
-- -----------------------------------------------------------------------

INSERT INTO character_relationships (source_character_id, target_character_id, relationship_type)
VALUES
    (1, 2, 'married to'),
    (2, 1, 'married to'),
    (2, 3, 'daughter of'),
    (3, 2, 'father of')
ON CONFLICT DO NOTHING;
