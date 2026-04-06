-- Cleanup Script: Remove all series starting with 'Perf' and their associated data
-- This script will delete all series with titles starting with 'Perf',
-- and cascade-delete all associated books, chapters, and characters.
--
-- WARNING: This is a destructive operation. Ensure you have a backup before running.
-- Run this script with: psql -U [user] -d [database] -f cleanup-perf-series.sql

BEGIN;

-- Delete all series that start with 'Perf' (case-insensitive)
-- Foreign key constraints with ON DELETE CASCADE will automatically:
--   - Delete all books associated with these series
--   - Delete all chapters in those books
--   - Delete all characters in these series
--   - Delete all character_books associations
--   - Delete all character_chapters associations
--   - Delete all character_relationships involving these characters
DELETE FROM series
WHERE LOWER(title) LIKE 'perf%';

-- Report the result
SELECT
    'Cleanup Complete: Removed all series starting with ''Perf'' and their associated data.' AS message,
    NOW() AS completed_at;

COMMIT;
