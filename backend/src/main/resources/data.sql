-- Seed data for development

INSERT INTO series (title, description)
VALUES
    ('The Lord of the Rings', 'An epic fantasy trilogy set in Middle-earth.');

INSERT INTO books (series_id, title, description, order_number)
VALUES
    (1, 'The Fellowship of the Ring', 'Book 1: The journey begins.', 1),
    (1, 'The Two Towers', 'Book 2: The war escalates.', 2),
    (1, 'The Return of the King', 'Book 3: The final battle.', 3);

INSERT INTO chapters (book_id, title, description, order_number)
VALUES
    (1, 'A Long-expected Party', 'Bilbo''s birthday celebration.', 1),
    (1, 'The Shadow of the Past', 'Gandalf reveals the truth.', 2),
    (2, 'The Departure of Boromir', 'A tragic loss.', 1),
    (3, 'The Return of the King', 'Aragorn is crowned.', 1);

INSERT INTO characters (series_id, first_name, middle_name, last_name, title, age, biography, height, weight, gender, eye_color, hair_color)
VALUES
    (1, 'Aragorn', NULL, 'Elessar', 'King', 87, 'Heir to the throne of Gondor, raised by elves in Rivendell.', '6''2"', '195 lbs', 'Male', 'Grey', 'Dark Brown'),
    (1, 'Arwen', NULL, 'Undómiel', 'Lady', 2778, 'Half-elven daughter of Elrond, forsook her immortality for love.', '5''8"', '130 lbs', 'Female', 'Grey', 'Dark'),
    (1, 'Elrond', NULL, NULL, 'Lord', 6000, 'Master of Rivendell, keeper of the ring Vilya.', '6''0"', '175 lbs', 'Male', 'Silver', 'Dark');

INSERT INTO character_books (character_id, book_id)
VALUES
    (1, 1),
    (1, 2),
    (1, 3),
    (2, 1),
    (2, 2),
    (3, 1);

INSERT INTO character_chapters (character_id, chapter_id)
VALUES
    (1, 1),
    (1, 2),
    (1, 3),
    (1, 4),
    (2, 1),
    (3, 1),
    (3, 2);

INSERT INTO character_relationships (source_character_id, target_character_id, relationship_type)
VALUES
    (1, 2, 'married to'),
    (2, 1, 'married to'),
    (2, 3, 'daughter of'),
    (3, 2, 'father of');
