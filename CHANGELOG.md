# Changelog

## 2026-12-16 - Add Event Entity (Feature 006)

### Added
- Events with name, type (War, Battle, Birth, Death, Beginning, Ending, Misc), optional start and end dates, and description, managed at `/events`.
- Links from an event to series, books, chapters, characters and locations. A book needs its series linked, and a chapter its book.
- Relationships between events: Before / After, At the same time as, Causes / Caused by, Part of / Parent of, and Related to. Each is stored once and shown with the opposite label on the other event. Loops of Causes or Part of are refused.
- Timeline order from dates plus Before / After and At the same time as, so undated events can be placed. Ordering that contradicts the dates or itself is refused, whether it comes from a new relationship or a date change.
- Event lists filtered by any combination of series, book, chapter, character, location, type and search, in timeline order and paginated in the database.
- "Events" in the navigation panel, and Events buttons on series and book pages that open the list scoped to them.

### Changed
- Database schema (Postgres + H2) now includes `events`, `event_relationships`, `event_series`, `event_books`, `event_chapters`, `event_characters` and `event_locations`.
- API errors now always include a `message`: the reason of any `ResponseStatusException`, and every field message for request validation failures. Before, most errors returned Spring's default body, which the UI couldn't show.

### Validation
- Backend: `mvn test` PASS (62 tests, 0 failures).
- Frontend: `npm run build` PASS, `npm run test` PASS (15 files, 34 tests).

## 2026-04-15 - Add Location Entity (Feature 005)

### Added
- Location backend model, DTO, repository, service, and controller layers.
- Location CRUD APIs and frontend location management UI (`/locations`).
- Containment APIs for add/remove/list and cycle preflight validation.
- Containment manager UI with inline validation and direct parent/child management.
- Series/book association APIs and location detail association controls.
- Scoped location navigation from global, series, and book contexts.

### Changed
- Database schema (Postgres + H2) now includes:
  - `locations`
  - `location_containment`
  - `location_series`
  - `location_books`
- Location delete flow now removes containment and association links before deletion.

### Validation
- Backend: `mvn test` PASS (30 tests, 0 failures).
- Frontend: `npm run build` PASS, `npm run test` PASS (9 files, 13 tests).

## 2026-04-06 - Author Name Linking (Feature 003)

### Added
- Mention authoring support in series, book, chapter, and character description fields using `{{...}}` syntax.
- Mention type-ahead suggestions endpoint and frontend mention input component.
- Mention resolution and preview-render APIs for save-time validation and display rendering.
- Persisted mention mapping model/table (`character_mentions`) with source-scoped synchronization.
- Character references endpoint and character-page references panel grouped by source type.
- Automated tests for mention parsing, APIs, rendering, reverse references, and rename-stability.

### Changed
- Description update flows now refresh mention mappings for series, books, chapters, and character biographies.
- Mention rendering now supports explicit missing-reference fallback for unavailable/deleted targets.
- Character route handling now supports mention-link context (`/characters/:characterId` and query-based context).

### Validation
- Backend: `mvn clean compile` PASS, `mvn test` PASS (30 tests, 0 failures).
- Frontend: `npm run build` PASS, `npm run test` PASS (9 test files, 9 passed).
- SC-001 latency evidence captured in feature quickstart/research notes.

## 2026-04-04 - More Edit Controls (Feature 002)

### Added
- Main-screen series creation flow with title and description input.
- Backend `POST /api/series` endpoint and request DTO for direct series creation.
- Reusable frontend `SeriesForm` and `CharacterEditDialog` components.
- Character edit controls on:
  - Series characters tab
  - Book characters tab
  - Standalone characters page
- Backend/API tests for:
  - Series creation success
  - Case-insensitive duplicate series title conflict
  - Full character profile update persistence
  - Locked character series assignment on edit

### Changed
- Series title validation now rejects duplicates case-insensitively using normalized title checks.
- Character edit flow now enforces fixed series assignment (`seriesId` cannot be changed during edit).
- Series selection page now supports create-series action and immediate list refresh after create.
- Character create flow on standalone page now supports explicit series selection.

### Notes
- Existing build warnings related to axios node-adapter externalization and large frontend chunk size remain non-fatal.

## 2026-04-04 - Series/Books/Chapters Feature

### Added
- Series domain with soft-delete behavior and navigation metadata (`bookCount`, `defaultBookId`, `nextStep`).
- Book and chapter domains with ordered hierarchy and contiguous order validation.
- Character scoping by series, plus character-book and character-chapter associations.
- Same-series relationship enforcement for character relationships.
- Backend REST APIs for series, books, chapters, scoped character listing, and association management.
- Frontend series-first routing flow:
  - `/` series selection
  - `/series/:seriesId` route resolution for direct-book vs book-selection
  - `/book/:bookId` book page with chapter and character tabs
- Frontend CRUD UI for books and chapters (create/edit/delete dialogs).
- Frontend character assignment flows at series and book scope.
- Backend integration and service tests for ordering, scoping, cascading deletes, navigation behavior, and performance.

### Performance
- Added load/performance test for `/api/series` with dataset:
  - 100 series
  - 1000 books
  - 10,000 chapters
  - 500 characters
- Verified median latency under target threshold (< 500 ms).

### Changed
- Updated database schemas (Postgres + H2) to include series/books/chapters/association tables and required indexes.
- Added cascade constraints in H2 schema to align behavior with Postgres for delete cascades.
- Updated seed data to include series/books/chapters and character associations.
- Updated README with hierarchy and API flow details.

### Notes
- Frontend unit/integration test tooling setup is currently blocked by npm registry/lockfile dependency issues in this environment.
