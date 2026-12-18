-- Cleanup Script: Remove all series starting with 'Perf' and their associated data
-- This script deletes all series with titles starting with 'Perf', the story elements
-- (characters, locations, events, objects) that are only in those series, and through
-- cascades their books, chapters, places, links and relationships.
--
-- WARNING: This is a destructive operation. Ensure you have a backup before running.
-- Run this script with: psql -U [user] -d [database] -f cleanup-perf-series.sql

BEGIN;

-- Elements that are in a Perf series and in no other series. Deleting a series only removes the
-- element's link to it, so the elements themselves are deleted first. Deleting an element also
-- deletes its details, places, links and relationships, and clears mentions of it.
DELETE FROM story_elements
WHERE id IN (
    SELECT es.element_id
    FROM element_series es
    JOIN series s ON s.id = es.series_id
    WHERE LOWER(s.title) LIKE 'perf%'
)
AND id NOT IN (
    SELECT es.element_id
    FROM element_series es
    JOIN series s ON s.id = es.series_id
    WHERE LOWER(s.title) NOT LIKE 'perf%'
);

-- Delete all series that start with 'Perf' (case-insensitive).
-- Foreign key constraints with ON DELETE CASCADE will automatically delete their books, the
-- chapters in those books, and every element's links to them.
DELETE FROM series
WHERE LOWER(title) LIKE 'perf%';

-- Report the result
SELECT
    'Cleanup Complete: Removed all series starting with ''Perf'' and their associated data.' AS message,
    NOW() AS completed_at;

COMMIT;
