# Data Model: Series and Book Management

## Entity: Series

- Purpose: Top-level story grouping and ownership scope for books and characters.
- Fields:
  - `id` (long, primary key)
  - `title` (string, required)
  - `description` (string, optional)
  - `isDeleted` (boolean, required, default false)
  - `deletedAt` (timestamp, optional)
  - `createdAt` (timestamp, required)
  - `updatedAt` (timestamp, required)
- Constraints:
  - Non-deleted series titles may repeat (no uniqueness requirement currently specified).
- Relationships:
  - One-to-many with Book
  - One-to-many with Character

## Entity: Book

- Purpose: Ordered work unit within a series.
- Fields:
  - `id` (long, primary key)
  - `seriesId` (long, required, foreign key -> Series)
  - `title` (string, required)
  - `description` (string, optional)
  - `orderNumber` (int, required, positive)
  - `createdAt` (timestamp, required)
  - `updatedAt` (timestamp, required)
- Constraints:
  - Unique (`seriesId`, `orderNumber`)
  - Service-level contiguous ordering validation per series
- Relationships:
  - Many-to-one with Series
  - One-to-many with Chapter
  - Many-to-many with Character through CharacterBook

## Entity: Chapter

- Purpose: Ordered subdivision of a book.
- Fields:
  - `id` (long, primary key)
  - `bookId` (long, required, foreign key -> Book)
  - `title` (string, required)
  - `description` (string, optional)
  - `orderNumber` (int, required, positive)
  - `createdAt` (timestamp, required)
  - `updatedAt` (timestamp, required)
- Constraints:
  - Unique (`bookId`, `orderNumber`)
  - Service-level contiguous ordering validation per book
- Relationships:
  - Many-to-one with Book
  - Many-to-many with Character through CharacterChapter

## Entity: Character (existing, extended)

- Added/updated fields:
  - `seriesId` (long, required, foreign key -> Series)
- Constraints:
  - Character must always belong to exactly one series.
  - Character must be associated to at least one Book in its series.
  - Character relationships allowed only where both characters share same `seriesId`.

## Entity: CharacterBook

- Purpose: Explicit association between character and book in same series.
- Fields:
  - `id` (long, primary key)
  - `characterId` (long, required, foreign key -> Character)
  - `bookId` (long, required, foreign key -> Book)
- Constraints:
  - Unique (`characterId`, `bookId`)
  - Character series must equal book series

## Entity: CharacterChapter

- Purpose: Explicit association between character and chapter where chapter's book is in same series.
- Fields:
  - `id` (long, primary key)
  - `characterId` (long, required, foreign key -> Character)
  - `chapterId` (long, required, foreign key -> Chapter)
- Constraints:
  - Unique (`characterId`, `chapterId`)
  - Character series must equal chapter.book.series

## Derived View Model: SeriesNavigationInfo

- Purpose: Frontend routing hint after selecting series.
- Fields:
  - `seriesId`
  - `bookCount`
  - `nextStep` enum: `BOOK_DIRECT` or `BOOK_SELECT`
  - `defaultBookId` (nullable, populated only for single-book series)

## State Transitions

- Series:
  - Active -> SoftDeleted (delete action)
- Book:
  - Created in existing series OR created with auto-created stand-alone series
- Character series reassignment:
  - Allowed only when relationship count == 0 AND book association count == 0 AND chapter association count == 0

## Validation Rules Summary

- Book orders contiguous and positive per series.
- Chapter orders contiguous and positive per book.
- Character associations and relationships cannot cross series boundaries.
- Character must have at least one book association.
- Soft-deleted series excluded from default selection/list APIs.
