# Tasks: Series and Book Management

**Feature**: 001-series-book-management  
**Branch**: `001-series-book-management`  
**Generated**: 2026-04-04  
**Plan**: [plan.md](./plan.md) | **Spec**: [spec.md](./spec.md)  

---

## Overview

This tasks file implements series, books, and chapters management with strict series scoping for characters. Total phases: 6 (Setup, Foundational, P1, P2, P3, Polish). Expected implementation order prioritizes P1 (navigation) → P2 (structure) → P3 (scoping). Parallel opportunites marked with **[P]**.

---

## Phase 1: Setup & Infrastructure

**Goal**: Prepare project environment, database schemas, and foundational dependencies  
**Independent Test**: Build compiles, migrations apply, test environment is ready

### Database & Schema

- [x] T001 Create SQL migrations for new tables (Series, Book, Chapter, CharacterBook, CharacterChapter) in `backend/src/main/resources/postgres/schema.sql`
- [x] T002 [P] Create H2 equivalents in `backend/src/main/resources/schema.sql`
- [x] T003 Add series-scoped indexes on `character.series_id`, `book.series_id` for query performance
- [x] T004 [P] Create seed data with sample series, books, chapters in `backend/src/main/resources/postgres/data.sql` and `data.sql`

### Backend Models

- [x] T005 Create `Series.java` model using R2DBC `@Table("series")` with soft-delete fields in `backend/src/main/java/com/storyhelper/model/`
- [x] T006 [P] Create `Book.java` model with foreign key to Series in `backend/src/main/java/com/storyhelper/model/`
- [x] T007 [P] Create `Chapter.java` model with foreign key to Book in `backend/src/main/java/com/storyhelper/model/`
- [x] T008 [P] Create `CharacterBook.java` (join entity) in `backend/src/main/java/com/storyhelper/model/`
- [x] T009 [P] Create `CharacterChapter.java` (join entity) in `backend/src/main/java/com/storyhelper/model/`
- [x] T010 [P] Update `Character.java` to add `seriesId` field and remove character creation without series assignment
- [x] T011 Create view model `SeriesNavigationInfo.java` with `bookCount`, `defaultBookId`, `nextStep` enum in `backend/src/main/java/com/storyhelper/dto/`

### Backend Repositories

- [x] T012 Create `SeriesRepository.java` extending R2dbcRepository with `findAllActive()` (excluding soft-deleted) in `backend/src/main/java/com/storyhelper/repository/`
- [x] T013 [P] Create `BookRepository.java` with `findBySeriesIdOrderByOrderNumber()` in `backend/src/main/java/com/storyhelper/repository/`
- [x] T014 [P] Create `ChapterRepository.java` with `findByBookIdOrderByOrderNumber()` in `backend/src/main/java/com/storyhelper/repository/`
- [x] T015 [P] Create `CharacterBookRepository.java` in `backend/src/main/java/com/storyhelper/repository/`
- [x] T016 [P] Create `CharacterChapterRepository.java` in `backend/src/main/java/com/storyhelper/repository/`
- [x] T017 Update `CharacterRepository.java` to add `findBySeriesId()` for series-scoped lookups

---

## Phase 2: Foundational Services & Validation

**Goal**: Implement core validations, series-scoped data access, and soft-delete behavior  
**Independent Test**: Service methods enforce all spec constraints; no cross-series data leaks possible

### Series Service (Core)

- [x] T018 Create `SeriesService.java` with CRUD operations and computed `SeriesNavigationInfo` in `backend/src/main/java/com/storyhelper/service/`
- [x] T019 Implement series soft-delete (`isDeleted` flag + `deletedAt` timestamp) in SeriesService
- [x] T020 Implement `getActiveSeriesForNavigation()` returning `List<SeriesNavigationInfo>` (book count + default book) in SeriesService
- [x] T021 [P] Create `BookService.java` with contiguous order validation per series in `backend/src/main/java/com/storyhelper/service/`
- [x] T022 [P] Add auto-create-stand-alone-series logic when Book is created without seriesId in BookService
- [x] T023 [P] Create `ChapterService.java` with contiguous order validation per book in `backend/src/main/java/com/storyhelper/service/`

### Character Scoping & Validation

- [x] T024 Extend `CharacterService.java` to:
  - Require `seriesId` on create/update
  - Block character deletion if related characters exist in relationships
  - Block series reassignment if any associations/relationships exist
- [x] T025 Create `CharacterAssociationValidator.java` to enforce:
  - Same-series validation for character-book and character-chapter associations
  - Prevent associations to books/chapters outside character's series
  - Require at least one book association per character
- [x] T026 [P] Update character relationship endpoints to validate both characters in same series before creating relationship
- [x] T027 Create `CharacterBookService.java` for managing character-book associations with series validation
- [x] T028 [P] Create `CharacterChapterService.java` for managing character-chapter associations with series validation

### Validation Feedback

- [x] T029 Create custom exception `CrossSeriesAssociationException.java` for validation errors
- [x] T030 [P] Create custom exception `ContiguousOrderingException.java` for ordering violations
- [x] T031 Return clear validation error messages for:
  - Duplicate/gap order numbers (FR-022)
  - Cross-series association attempts (FR-016, FR-017)
  - Character with no book association (FR-019)
  - Series reassignment while links exist (FR-020)

---

## Phase 3: User Story 1 — Series Selection and Navigation (Priority: P1)

**Goal**: Implement series-first UI and routing logic so users select a series, then route to book picker or directly into single-book  
**User Story**: [See spec.md § User Story 1](./spec.md#user-story-1--select-and-navigate-story-context-priority-p1)  
**Independent Test**: Create two series (one with 1 book, one with 3 books); verify series list page loads, navigation routes correctly per book count  
**Acceptance Scenarios**: [spec.md § Acceptance Scenarios](./spec.md#acceptance-scenarios)

### Backend API

- [x] T032 Create `SeriesController.java` with:
  - `GET /api/series` → returns `List<SeriesNavigationInfo>` (active series only)
  - `GET /api/series/{id}` → returns series detail with `nextStep` metadata
- [x] T033 [P] Create `BookController.java` with:
  - `GET /api/books?seriesId={id}` → ordered books for series
  - `GET /api/books/{id}` → single book detail
- [x] T034 [P] Create `ChapterController.java` with:
  - `GET /api/chapters?bookId={id}` → ordered chapters for book

### Frontend Routes & Pages

- [x] T035 Update `src/App.tsx` to add routes:
  - `/` → SeriesSelectionPage
  - `/series/:seriesId` → conditional: BookPage (if 1 book) or BookSelectionPage (if 2+ books)
  - `/book/:bookId` → BookPage
- [x] T036 Create `src/pages/SeriesSelectionPage.tsx` with:
  - List of active series (fetched from `/api/series`)
  - Click to select → navigate per `nextStep` metadata
  - Empty state when no series exist → prompt to create first series
- [x] T037 [P] Create `src/pages/BookSelectionPage.tsx` with:
  - List of books in selected series (ordered)
  - Series-characters tab showing characters in series (placeholder, populated in P3)
  - Click book → navigate to BookPage
- [x] T038 [P] Update `src/pages/CharactersPage.tsx` to become `src/pages/BookPage.tsx`:
  - Show book title, chapters list (ordered)
  - Book-characters tab (placeholder, populated in P3)
  - Add chapter button (implement in Phase 4)
  - Characters remain at top level (refactored in Phase 5)

### Navigation Logic Tests

- [ ] T039 Write integration test: series selection → single-book series → direct to BookPage
- [ ] T040 [P] Write integration test: series selection → multi-book series → BookSelectionPage → book list loads
- [ ] T041 [P] Write frontend routing test: verify conditional routing per `nextStep` metadata

---

## Phase 4: User Story 2 — Books and Chapters Organization (Priority: P2)

**Goal**: Implement ordered book/chapter CRUD with contiguous validation so writers can structure series and books  
**User Story**: [See spec.md § User Story 2](./spec.md#user-story-2--organize-books-and-chapters-priority-p2)  
**Independent Test**: Create series, add books with order 1,2,3; add chapters to book 1 with order 1,2,3; verify ordered display and rejection of gaps  
**Acceptance Scenarios**: [spec.md § Acceptance Scenarios](./spec.md#acceptance-scenarios-2)

### Backend CRUD & Validation

- [x] T042 Implement `BookService.createBook()` with:
  - Accept existing seriesId OR auto-create stand-alone series
  - Validate contiguous book order within series
  - Prevent duplicate order in same series
- [x] T043 [P] Implement `BookService.updateBook()` with order validation
- [x] T044 [P] Implement `BookService.deleteBook()` with cascade to chapters and associations
- [x] T045 [P] Implement `ChapterService.createChapter()` with:
  - Validate contiguous chapter order within book
  - Prevent duplicate order in same book
- [x] T046 [P] Implement `ChapterService.updateChapter()` with order validation
- [x] T047 [P] Implement `ChapterService.deleteChapter()` with cascade to associations

### Book & Chapter APIs

- [x] T048 Extend `BookController.java` with:
  - `POST /api/books` → create book (with optional seriesId for auto-creation)
  - `PUT /api/books/{id}` → update book
  - `DELETE /api/books/{id}` → soft-delete or hard-delete per design
- [x] T049 [P] Extend `ChapterController.java` with:
  - `POST /api/chapters` → create chapter
  - `PUT /api/chapters/{id}` → update chapter
  - `DELETE /api/chapters/{id}` → delete chapter

### Frontend CRUD UI

- [x] T050 Create `src/components/BookForm.tsx` for create/edit with:
  - Title, description, order number inputs
  - Series picker (or auto-create hint)
  - Form validation showing duplicate order feedback
- [x] T051 [P] Create `src/components/ChapterForm.tsx` for create/edit with:
  - Title, description, order number inputs
  - Form validation showing duplicate order feedback
- [x] T052 [P] Update `BookSelectionPage.tsx` to include:
  - "New Book" button → BookForm dialog
  - Edit / Delete actions per book
- [x] T053 [P] Update `BookPage.tsx` to include:
  - "New Chapter" button → ChapterForm dialog
  - Chapter list with edit/delete actions
  - "Back to Series" link

### Book/Chapter Tests

- [x] T054 Write service test: create book with contiguous order 1,2,3; reject order 5
- [x] T055 [P] Write service test: create chapter with contiguous order 1,2,3; reject gaps
- [x] T056 [P] Write API test: verify book list returns ordered by order_number
- [x] T057 [P] Write API test: verify chapter list returns ordered by order_number
- [x] T058 [P] Write API test: verify delete book cascades chapters
- [ ] T059 [P] Write frontend test: book form validation feedback on duplicate order

---

## Phase 5: User Story 3 & 4 — Character Scoping and Associations (Priority: P3)

**Goal**: Scope characters to series; allow book/chapter associations within series; block cross-series relationships; show scoped character tabs  
**User Stories**: [P3 spec.md § Stories 3 & 4](./spec.md#user-story-3--scope-characters-to-series-books-and-chapters-priority-p3)  
**Independent Test**: Assign characters to series, link to books/chapters in same series, verify cross-series rejection, view series/book character tabs  
**Acceptance Scenarios**: [spec.md § Acceptance Scenarios](./spec.md#acceptance-scenarios-3)

### Character-Series Ownership

- [x] T060 Update character create/list flows to require series assignment
- [x] T061 [P] Update `CharacterController.java` to add:
  - `GET /api/characters?seriesId={id}` → characters in series (paginated)
  - `GET /api/series/{seriesId}/characters` → characters in series context
- [x] T062 [P] Update `CharacterService.java` to:
  - Block character creation without seriesId
  - Validate series exists before assignment
  - Prevent series reassignment while character has associations/relationships

### Character-Book Associations

- [x] T063 Create `CharacterBookController.java` with:
  - `POST /api/characters/{charId}/books/{bookId}` → associate
  - `DELETE /api/characters/{charId}/books/{bookId}` → disassociate
- [x] T064 [P] Implement `CharacterBookService.associateCharacterToBook()` with:
  - Validate character and book in same series
  - Enforce unique (characterId, bookId) pair
  - Prevent duplicate associations
- [x] T065 [P] Implement validation: character must have ≥1 book association (FR-019)

### Character-Chapter Associations

- [x] T066 Create `CharacterChapterController.java` with:
  - `POST /api/characters/{charId}/chapters/{chapterId}` → associate
  - `DELETE /api/characters/{charId}/chapters/{chapterId}` → disassociate
- [x] T067 [P] Implement `CharacterChapterService.associateCharacterToChapter()` with:
  - Validate character.seriesId == chapter.book.seriesId
  - Enforce unique (characterId, chapterId) pair
- [x] T068 [P] Validate cascading deletion: remove chapter → remove character-chapter associations

### Character Relationship Scoping

- [x] T069 Update `CharacterService.addRelationship()` to:
  - Block relationships between characters in different series
  - Return validation error message
- [x] T070 [P] Update `CharacterController.java` to filter existing relationships by series scope

### Character Association UI

- [x] T071 Create `src/components/CharacterSeriesForm.tsx` (refactored from edit form) with:
  - Series picker (non-editable once created, unless no associations exist)
  - Book, chapter association checkboxes
  - Validation feedback for unmet minimum associations
- [x] T072 [P] Update `SeriesSelectionPage.tsx` "Series Characters" tab:
  - Show all characters in selected series with avatars/names
  - "Assign Character" and "Remove" actions (manage associations)
- [x] T073 [P] Update `BookPage.tsx` "Book Characters" tab:
  - Show characters linked to this book
  - "Assign from Series" dropdown → link existing character
  - Only display characters in book's series
- [x] T074 [P] Update `CharacterCard.tsx` to hide cross-series edit warnings (now enforced server-side)

### Character Scoping Tests

- [x] T075 Write service test: character in series A cannot associate with book in series B
- [x] T076 [P] Write service test: character must have ≥1 book association
- [x] T077 [P] Write service test: relationship between characters in different series blocked
- [x] T078 [P] Write API test: `/api/characters?seriesId=X` returns only characters in series X
- [x] T079 [P] Write API test: character series reassignment blocked while associations exist
- [ ] T080 [P] Write frontend test: series character tab shows only series members
- [ ] T081 [P] Write frontend test: book character tab shows only book-linked characters

---

## Phase 6: Polish & Cross-Cutting Concerns

**Goal**: Error handling, documentation, performance tuning, and end-to-end integration  
**Independent Test**: All user journeys (P1, P2, P3) execute without errors; no data leaks; performance within SLA

### Error Handling & Validation Messaging

- [x] T082 Audit all validation errors for clarity (FR-022; see research.md Decision 1,2,3,4):
  - Contiguous order violation → "Book order must be sequential; gaps detected"
  - Cross-series association → "Character in Series A cannot associate with Book in Series B"
  - Missing minimum associations → "Character must be linked to at least one book"
  - Series reassignment blocked → "Cannot move character series while relationships exist; remove all associations first"
- [x] T083 [P] Add frontend toast notifications for validation failures (use existing `sonner` package)

### Documentation & Seed Data

- [x] T084 Create sample series/books/chapters in `backend/src/main/resources/data.sql`:
  - Example series "The Lord of the Rings" with books
  - Example characters linked to books/chapters
- [x] T085 [P] Update `README.md` with:
  - Series-book-chapter hierarchy description
  - Example API flows for series selection → book pick → character assignment

### End-to-End Integration

- [x] T086 Write test: series create → add books → add chapters → assign characters → verify all constraints
- [x] T087 [P] Write test: soft-delete series → verify removed from series list, child data remains
- [x] T088 [P] Write test: navigation P1 flow: select series → direct to book (if 1) or book list (if 2+)

### Performance & Indexes

- [x] T089 Verify query indexes on:
  - `character.series_id`
  - `book.series_id`, `book.order_number`
  - `chapter.book_id`, `chapter.order_number`
  - `character_book.character_id`, `character_book.book_id`
  - `character_chapter.character_id`, `character_chapter.chapter_id`
- [x] T090 [P] Run load test: 100 series, 1000 books, 10K chapters, 500 characters, verify P1 navigation < 500ms median

### Cleanup & Final Validation

- [x] T091 Remove any debug logs or temporary test fixtures
- [x] T092 [P] Run full build: `mvn clean compile` + `npm run build` (zero errors)
- [x] T093 [P] Run all tests: backend unit + integration, frontend unit + integration
- [x] T094 [P] Update CHANGELOG with Series/Books/Chapters feature summary

---

## Dependency Graph

```
Phase 1 (Setup) → Phase 2 (Foundational) → Phase 3 (P1) ↘
                                          Phase 4 (P2) → Phase 6 (Polish)
                                          Phase 5 (P3) ↗
```

**P1 Blocker for P2 & P3**: Phase 2 (services + validation) must complete before P2/P3 features can be tested independently.  
**P2 & P3 Parallelizable**: Once Phase 2 is done, P2 (books/chapters) and P3 (character scoping) can proceed in parallel with only minor ordering constraints (e.g., character service updates needed by both).

---

## Parallel Execution Examples

### Fastest Path (assuming 2 developers)

1. **Developer A**: Phase 1 setup (T001–T017)
2. **Developer B** (meanwhile): Phase 2 services design (T018–T031)
3. **A + B together**: Phase 2 (complete T018–T031)
4. **Developer A**: Phase 3 back-end API (T032–T034) → Phase 3 frontend (T035–T038)
5. **Developer B** (parallel): Phase 4 back-end CRUD (T042–T047) → frontend CRUD UI (T050–T053)
6. **After A finishes P3**: Developer B wraps Phase 4, then both do Phase 5 (character scoping)
7. **A + B together**: Phase 6 polish, testing, final validation

---

## Independent Test Criteria per Phase

| Phase | Independent Test | Success Condition |
|-------|-----------------|-------------------|
| 1 | Build + migrations apply | `mvn compile` + `npm run build` pass; DB schemas exist |
| 2 | Service constraint validation | API rejects cross-series attempts; validates ordering |
| 3 | Series selection navigation | User selects series, routed to book picker or directly into book |
| 4 | Book/chapter ordering | Create books 1,2,3; reject 5; chapters ordered in UI |
| 5 | Character scoping | Assign character to series; prevent cross-series links |
| 6 | End-to-end flow | Full user journey P1→P2→P3 without errors or data leaks |

---

## Implementation Strategy

**MVP Scope**: Phases 1–3 (setup + P1 navigation with basic series/book read-only views)  
**Incremental Delivery v1.1**: Add Phase 4 (books/chapters CRUD after P1 validation)  
**Incremental Delivery v1.2**: Add Phase 5 (character scoping) after books/chapters proven stable  
**Incremental Delivery v1.3**: Phase 6 polish and performance tuning  

**Tip**: Keep character-series scoping (Phase 5) decoupled from P1/P2 so those flows can ship first; Phase 5 refactors character service without breaking existing character views.
